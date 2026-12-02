"use client";

import { useCallback, useRef, useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { streamRequest } from "@/lib/api/stream";
import { ApiError } from "@/lib/api/client";
import type { Citation, Source } from "@/lib/types";

export interface SearchState {
  query: string;
  answer: string;
  sources: Source[];
  citations: Citation[];
  relatedQuestions: string[];
  modelKey: string | null;
  provider: string | null;
  conversationId: string | null;
}

const EMPTY: SearchState = {
  query: "",
  answer: "",
  sources: [],
  citations: [],
  relatedQuestions: [],
  modelKey: null,
  provider: null,
  conversationId: null,
};

export function useSearch(initial?: Partial<SearchState>) {
  const queryClient = useQueryClient();
  const [state, setState] = useState<SearchState>({ ...EMPTY, ...initial });
  const [streaming, setStreaming] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const abortRef = useRef<AbortController | null>(null);

  const stop = useCallback(() => {
    abortRef.current?.abort();
    abortRef.current = null;
    setStreaming(false);
  }, []);

  const run = useCallback(
    async (query: string, modelKey = "auto") => {
      const trimmed = query.trim();
      if (!trimmed || streaming) return;
      const controller = new AbortController();
      abortRef.current = controller;
      setStreaming(true);
      setError(null);
      setState({ ...EMPTY, query: trimmed });

      let answer = "";
      try {
        await streamRequest({
          path: "/api/v1/search/stream",
          body: { query: trimmed, modelKey },
          signal: controller.signal,
          onEvent: (event, data) => {
            const payload = data as Record<string, unknown>;
            if (event === "search_start") {
              setState((current) => ({
                ...current,
                conversationId: String(payload.conversationId ?? ""),
                sources: (payload.sources as Source[]) ?? [],
                relatedQuestions: (payload.relatedQuestions as string[]) ?? [],
                modelKey: String(payload.model ?? ""),
                provider: String(payload.provider ?? ""),
              }));
            } else if (event === "delta") {
              answer += String(payload.text ?? "");
              setState((current) => ({ ...current, answer }));
            } else if (event === "done") {
              setState((current) => ({
                ...current,
                citations: (payload.citations as Citation[]) ?? [],
                conversationId: String(payload.conversationId ?? current.conversationId ?? ""),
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
              : new ApiError(500, "STREAM_FAILED", "The search stream failed."),
          );
        }
      } finally {
        setStreaming(false);
        abortRef.current = null;
        void queryClient.invalidateQueries({ queryKey: ["search-history"] });
      }
    },
    [queryClient, streaming],
  );

  return { ...state, streaming, error, run, stop, setError };
}
