"use client";

import { useCallback, useRef, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { streamRequest } from "@/lib/api/stream";
import { ApiError } from "@/lib/api/client";
import type { Message, Source } from "@/lib/types";

export interface ChatMessageView extends Message {
  pending?: boolean;
}

interface UseChatOptions {
  conversationId: string;
  initialMessages: Message[];
  initialModelKey: string | null;
}

export function useChat({ conversationId, initialMessages, initialModelKey }: UseChatOptions) {
  const queryClient = useQueryClient();
  const [messages, setMessages] = useState<ChatMessageView[]>(initialMessages);
  const [modelKey, setModelKey] = useState<string>(initialModelKey ?? "auto");
  const [streaming, setStreaming] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const [sources, setSources] = useState<Source[]>([]);
  const abortRef = useRef<AbortController | null>(null);

  const invalidate = useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ["conversation", conversationId] });
    void queryClient.invalidateQueries({ queryKey: ["chat-conversations"] });
  }, [conversationId, queryClient]);

  const stop = useCallback(() => {
    abortRef.current?.abort();
    abortRef.current = null;
    setStreaming(false);
  }, []);

  const runStream = useCallback(
    async (path: string, body: Record<string, unknown>, placeholderId: string) => {
      const controller = new AbortController();
      abortRef.current = controller;
      setStreaming(true);
      setError(null);
      let accumulated = "";

      try {
        await streamRequest({
          path,
          body,
          signal: controller.signal,
          onEvent: (event, data) => {
            const payload = data as Record<string, unknown>;
            if (event === "message_start") {
              setMessages((current) =>
                current.map((message) =>
                  message.id === placeholderId
                    ? {
                        ...message,
                        id: String(payload.messageId ?? placeholderId),
                        modelKey: String(payload.model ?? modelKey),
                      }
                    : message,
                ),
              );
            } else if (event === "sources") {
              setSources((payload.sources as Source[]) ?? []);
            } else if (event === "delta") {
              const text = String(payload.text ?? "");
              accumulated += text;
              setMessages((current) =>
                current.map((message) =>
                  message.id === placeholderId ? { ...message, content: accumulated } : message,
                ),
              );
            } else if (event === "done") {
              setMessages((current) =>
                current.map((message) =>
                  message.id === placeholderId
                    ? {
                        ...message,
                        status: "COMPLETE",
                        pending: false,
                        outputTokens: (payload.outputTokens as number) ?? null,
                        inputTokens: (payload.inputTokens as number) ?? null,
                      }
                    : message,
                ),
              );
            } else if (event === "error") {
              setError(new ApiError(502, String(payload.code ?? "PROVIDER_ERROR"), String(payload.message)));
              setMessages((current) =>
                current.map((message) =>
                  message.id === placeholderId
                    ? { ...message, status: "FAILED", pending: false, content: accumulated }
                    : message,
                ),
              );
            }
          },
        });
      } catch (caught) {
        if ((caught as Error)?.name === "AbortError") {
          setMessages((current) =>
            current.map((message) =>
              message.id === placeholderId
                ? { ...message, status: "COMPLETE", pending: false, content: accumulated }
                : message,
            ),
          );
        } else {
          const apiError =
            caught instanceof ApiError
              ? caught
              : new ApiError(500, "STREAM_FAILED", "The response stream failed.");
          setError(apiError);
          setMessages((current) =>
            current.map((message) =>
              message.id === placeholderId
                ? { ...message, status: "FAILED", pending: false, content: accumulated }
                : message,
            ),
          );
        }
      } finally {
        setStreaming(false);
        abortRef.current = null;
        invalidate();
      }
    },
    [invalidate, modelKey],
  );

  const send = useCallback(
    async (content: string, webSearch = false) => {
      const trimmed = content.trim();
      if (!trimmed || streaming) return;
      setSources([]);
      const now = new Date().toISOString();
      const userMessage: ChatMessageView = {
        id: `local-user-${Date.now()}`,
        role: "USER",
        content: trimmed,
        modelKey: modelKey === "auto" ? null : modelKey,
        status: "COMPLETE",
        inputTokens: null,
        outputTokens: null,
        finishReason: null,
        errorMessage: null,
        createdAt: now,
      };
      const placeholder: ChatMessageView = {
        id: `local-assistant-${Date.now()}`,
        role: "ASSISTANT",
        content: "",
        modelKey: modelKey === "auto" ? null : modelKey,
        status: "STREAMING",
        inputTokens: null,
        outputTokens: null,
        finishReason: null,
        errorMessage: null,
        createdAt: now,
        pending: true,
      };
      setMessages((current) => [...current, userMessage, placeholder]);
      await runStream(
        `/api/v1/chat/conversations/${conversationId}/stream`,
        { content: trimmed, modelKey, webSearch },
        placeholder.id,
      );
    },
    [conversationId, modelKey, runStream, streaming],
  );

  const regenerate = useCallback(
    async (messageId: string) => {
      if (streaming) return;
      setMessages((current) => current.filter((message) => message.id !== messageId));
      const placeholder: ChatMessageView = {
        id: `local-assistant-${Date.now()}`,
        role: "ASSISTANT",
        content: "",
        modelKey: modelKey === "auto" ? null : modelKey,
        status: "STREAMING",
        inputTokens: null,
        outputTokens: null,
        finishReason: null,
        errorMessage: null,
        createdAt: new Date().toISOString(),
        pending: true,
      };
      setMessages((current) => [...current, placeholder]);
      await runStream(`/api/v1/chat/messages/${messageId}/regenerate`, { modelKey }, placeholder.id);
    },
    [modelKey, runStream, streaming],
  );

  /** Generates a fresh reply to an existing user message (used after editing it). */
  const continueFrom = useCallback(
    async (userMessageId: string) => {
      if (streaming) return;
      setMessages((current) => {
        const index = current.findIndex((message) => message.id === userMessageId);
        return index === -1 ? current : current.slice(0, index + 1);
      });
      const placeholder: ChatMessageView = {
        id: `local-assistant-${Date.now()}`,
        role: "ASSISTANT",
        content: "",
        modelKey: modelKey === "auto" ? null : modelKey,
        status: "STREAMING",
        inputTokens: null,
        outputTokens: null,
        finishReason: null,
        errorMessage: null,
        createdAt: new Date().toISOString(),
        pending: true,
      };
      setMessages((current) => [...current, placeholder]);
      await runStream(`/api/v1/chat/messages/${userMessageId}/continue`, { modelKey }, placeholder.id);
    },
    [modelKey, runStream, streaming],
  );

  return {
    messages,
    modelKey,
    setModelKey,
    streaming,
    error,
    send,
    regenerate,
    continueFrom,
    stop,
    setError,
    sources,
  };
}
