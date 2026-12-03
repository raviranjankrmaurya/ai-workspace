"use client";

import { useCallback, useRef, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { streamRequest } from "@/lib/api/stream";
import { ApiError } from "@/lib/api/client";
import type { AskMode, Citation, Source } from "@/lib/types";

export interface AskState {
  question: string;
  answer: string;
  sources: Source[];
  citations: Citation[];
  relatedQuestions: string[];
  conversationId: string | null;
  modelKey: string | null;
  provider: string | null;
  incognito: boolean;
}

const EMPTY: AskState = {
  question: "",
  answer: "",
  sources: [],
  citations: [],
  relatedQuestions: [],
  conversationId: null,
  modelKey: null,
  provider: null,
  incognito: false,
};

interface AskOptions {
  conversationId?: string | null;
  mode?: AskMode;
  incognito?: boolean;
  modelKey?: string;
  attachmentIds?: string[];
}

/** Streaming state machine for the unified ask surface (search + chat in one). */
export function useAsk() {
  const queryClient = useQueryClient();
  const [state, setState] = useState<AskState>(EMPTY);
  const [streaming, setStreaming] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const abortRef = useRef<AbortController | null>(null);

  const stop = useCallback(() => {
    abortRef.current?.abort();
    abortRef.current = null;
    setStreaming(false);
  }, []);

  const ask = useCallback(
    async (question: string, options: AskOptions = {}) => {
      const trimmed = question.trim();
      if (!trimmed || streaming) return;
      const mode = options.mode ?? "SEARCH";
      const incognito = Boolean(options.incognito);
      const controller = new AbortController();
      abortRef.current = controller;
      setStreaming(true);
      setError(null);
      setState({ ...EMPTY, question: trimmed, incognito });

      let answer = "";
      try {
        await streamRequest({
          path: "/api/v1/ask/stream",
          body: {
            content: trimmed,
            modelKey: options.modelKey ?? "auto",
            mode,
            incognito,
            conversationId: options.conversationId ?? undefined,
            attachmentIds: options.attachmentIds ?? undefined,
          },
          signal: controller.signal,
          onEvent: (event, data) => {
            const payload = data as Record<string, unknown>;
            if (event === "message_start") {
              setState((current) => ({
                ...current,
                conversationId: (payload.conversationId as string) ?? null,
                modelKey: (payload.model as string) ?? null,
                provider: (payload.provider as string) ?? null,
                incognito: Boolean(payload.incognito),
              }));
            } else if (event === "sources") {
              setState((current) => ({ ...current, sources: (payload.sources as Source[]) ?? [] }));
            } else if (event === "delta") {
              answer += String(payload.text ?? "");
              setState((current) => ({ ...current, answer }));
            } else if (event === "done") {
              setState((current) => ({
                ...current,
                citations: (payload.citations as Citation[]) ?? [],
                conversationId: (payload.conversationId as string) ?? current.conversationId,
              }));
            } else if (event === "error") {
              setError(new ApiError(502, String(payload.code ?? "PROVIDER_ERROR"), String(payload.message)));
            }
          },
        });
      } catch (caught) {
        if ((caught as Error)?.name !== "AbortError") {
          setError(
            caught instanceof ApiError
              ? caught
              : new ApiError(500, "STREAM_FAILED", "The request failed."),
          );
        }
      } finally {
        setStreaming(false);
        abortRef.current = null;
        if (!incognito) {
          void queryClient.invalidateQueries({ queryKey: ["chat-conversations"] });
        }
      }
    },
    [queryClient, streaming],
  );

  const reset = useCallback(() => {
    abortRef.current?.abort();
    setState(EMPTY);
    setError(null);
    setStreaming(false);
  }, []);

  return { ...state, streaming, error, ask, stop, reset };
}
