"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState } from "react";
import { ArrowUp, EyeOff, Globe, Loader2, MessageSquare, Sparkles } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { Markdown } from "@/components/chat/markdown";
import { ModelSelector } from "@/components/chat/model-selector";
import { SourceCard } from "@/components/search/source-card";
import { ErrorState } from "@/components/common/error-state";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Textarea } from "@/components/ui/textarea";
import { useAsk } from "@/lib/hooks/use-ask";
import { useAuthStore } from "@/lib/stores/auth-store";
import { useUiStore } from "@/lib/stores/ui-store";
import { linkifyCitations } from "@/lib/citations";
import { cn } from "@/lib/utils";
import type { AskMode } from "@/lib/types";

const SUGGESTIONS: { label: string; mode: AskMode }[] = [
  { label: "What changed in Spring Boot 3.4?", mode: "SEARCH" },
  { label: "Explain SSE vs WebSockets", mode: "CHAT" },
  { label: "Latest AI model releases this week", mode: "SEARCH" },
  { label: "Write a Postgres index for a slow query", mode: "CHAT" },
];

const MODES: { id: AskMode; label: string; icon: typeof Globe; hint: string }[] = [
  { id: "SEARCH", label: "Search", icon: Globe, hint: "Ground the answer in live web sources with citations" },
  { id: "CHAT", label: "Chat", icon: MessageSquare, hint: "Answer from the model alone, no web retrieval" },
];

export function AskHome() {
  const router = useRouter();
  const user = useAuthStore((state) => state.user);
  const incognito = useUiStore((state) => state.incognito);
  const [draft, setDraft] = useState("");
  const [mode, setMode] = useState<AskMode>("SEARCH");
  const [modelKey, setModelKey] = useState(user?.defaultModelKey ?? "auto");
  const { question, answer, sources, citations, conversationId, modelKey: usedModel, streaming, error, ask, stop, reset } =
    useAsk();
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: streaming ? "auto" : "smooth", block: "end" });
  }, [answer, streaming]);

  const submit = async (value?: string, nextMode?: AskMode) => {
    const text = (value ?? draft).trim();
    if (!text) return;
    setDraft("");
    const activeMode = nextMode ?? mode;
    setMode(activeMode);
    await ask(text, {
      mode: activeMode,
      incognito,
      modelKey,
      conversationId: question ? conversationId : null,
    });
  };

  const hasAnswer = Boolean(question);
  const modeMeta = MODES.find((item) => item.id === mode)!;

  return (
    <>
      <PageHeader
        title={hasAnswer ? "Answer" : "Ratvic"}
        subtitle={incognito ? "Incognito · nothing is saved" : "Search and chat in one place"}
        actions={incognito ? <Badge tone="accent">Incognito</Badge> : undefined}
      />

      <div className="flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-3xl px-4 py-6 md:px-6">
          {!hasAnswer ? (
            <div className="pt-6">
              <div className="flex items-center gap-2">
                <span className="flex size-9 items-center justify-center rounded-card border border-hairline bg-surface">
                  <Sparkles className="size-4 text-muted" strokeWidth={1.7} />
                </span>
                <div>
                  <h1 className="text-headline font-medium tracking-tight text-ink">
                    What do you want to know?
                  </h1>
                  <p className="text-small text-muted">
                    Ask once — Ratvic searches the web, cites what it read, and keeps the thread going.
                  </p>
                </div>
              </div>

              <div className="mt-6 grid gap-2 sm:grid-cols-2">
                {SUGGESTIONS.map((suggestion) => (
                  <button
                    key={suggestion.label}
                    type="button"
                    onClick={() => void submit(suggestion.label, suggestion.mode)}
                    className="flex items-start gap-2 rounded-card border border-hairline bg-surface px-3.5 py-3 text-left text-small text-muted transition-colors hover:border-soft/50 hover:text-ink"
                  >
                    {suggestion.mode === "SEARCH" ? (
                      <Globe className="mt-0.5 size-3.5 shrink-0 text-soft" />
                    ) : (
                      <MessageSquare className="mt-0.5 size-3.5 shrink-0 text-soft" />
                    )}
                    {suggestion.label}
                  </button>
                ))}
              </div>
            </div>
          ) : (
            <div className="space-y-5">
              <div className="flex items-start justify-between gap-3">
                <h1 className="text-title font-medium text-ink">{question}</h1>
                <Button variant="ghost" size="sm" onClick={reset} className="shrink-0">
                  New
                </Button>
              </div>

              {error ? <ErrorState error={error} onRetry={() => void submit(question, mode)} /> : null}

              <div className="hairline-card p-5">
                <div className="flex flex-wrap items-center gap-2 text-caption text-soft">
                  <span className="flex size-5 items-center justify-center rounded-[6px] bg-ink">
                    <span className="size-1.5 rounded-[1px] bg-canvas" />
                  </span>
                  <span>{usedModel ?? modelKey}</span>
                  {mode === "SEARCH" ? <span>· {sources.length} sources</span> : <span>· model only</span>}
                  {streaming ? <span>· streaming…</span> : null}
                  {incognito ? (
                    <span className="inline-flex items-center gap-1 text-accent">
                      <EyeOff className="size-3" /> incognito
                    </span>
                  ) : null}
                </div>
                <div className="mt-3">
                  {answer ? (
                    <Markdown content={mode === "SEARCH" ? linkifyCitations(answer, sources) : answer} />
                  ) : (
                    <p className="flex items-center gap-1.5 text-small text-soft">
                      {mode === "SEARCH" ? "Searching the web" : "Thinking"}
                      <span className="inline-block h-3 w-[2px] animate-caret bg-soft" />
                    </p>
                  )}
                </div>
              </div>

              {sources.length > 0 ? (
                <section>
                  <h2 className="text-caption font-medium uppercase tracking-[0.08em] text-soft">Sources</h2>
                  <div className="mt-2 grid gap-2">
                    {sources.map((source) => (
                      <SourceCard key={source.index} source={source} />
                    ))}
                  </div>
                </section>
              ) : null}

              {citations.length > 0 && !streaming ? (
                <p className="text-caption text-soft">
                  {citations.length} inline citation{citations.length === 1 ? "" : "s"} linked to the sources
                  above.
                </p>
              ) : null}

              {!streaming && conversationId && !incognito ? (
                <Button variant="secondary" size="sm" asChild>
                  <Link href={`/chat/${conversationId}`}>Continue in chat →</Link>
                </Button>
              ) : null}
            </div>
          )}
          <div ref={bottomRef} className="h-2" />
        </div>
      </div>

      <div className="shrink-0 border-t border-hairline bg-canvas px-4 py-3 md:px-6">
        <div className="mx-auto w-full max-w-3xl">
          <div className="rounded-panel border border-hairline bg-surface px-3 py-2.5 shadow-subtle focus-within:border-soft/60">
            <div className="flex items-start gap-2">
              <Textarea
                value={draft}
                rows={1}
                placeholder={hasAnswer ? "Ask a follow-up…" : "Ask anything…"}
                onChange={(event) => setDraft(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter" && !event.shiftKey) {
                    event.preventDefault();
                    void submit();
                  }
                }}
                className="min-h-9 py-1.5"
                aria-label="Question"
              />
              {streaming ? (
                <Button variant="secondary" size="sm" onClick={stop}>
                  Stop
                </Button>
              ) : (
                <Button
                  variant="primary"
                  size="icon"
                  onClick={() => void submit()}
                  disabled={!draft.trim()}
                  aria-label="Ask"
                >
                  <ArrowUp className="size-4" />
                </Button>
              )}
            </div>
            <div className="mt-1.5 flex flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-1.5">
                {MODES.map((item) => (
                  <button
                    key={item.id}
                    type="button"
                    title={item.hint}
                    onClick={() => setMode(item.id)}
                    aria-pressed={mode === item.id}
                    className={cn(
                      "inline-flex h-7 items-center gap-1.5 rounded-pill border px-2.5 text-caption transition-colors",
                      mode === item.id
                        ? "border-transparent bg-ink text-canvas"
                        : "border-hairline text-soft hover:text-ink",
                    )}
                  >
                    <item.icon className="size-3.5" strokeWidth={1.8} />
                    {item.label}
                  </button>
                ))}
                <ModelSelector value={modelKey} onChange={setModelKey} compact />
              </div>
              <span className="text-caption text-soft">
                {streaming ? (
                  <span className="inline-flex items-center gap-1.5">
                    <Loader2 className="size-3 animate-spin" /> working
                  </span>
                ) : (
                  modeMeta.hint
                )}
              </span>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}
