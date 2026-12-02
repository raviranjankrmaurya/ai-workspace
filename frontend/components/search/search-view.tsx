"use client";

import { useEffect, useState } from "react";
import * as DialogPrimitive from "@radix-ui/react-dialog";
import { ArrowUp, Globe, Image as ImageIcon, Loader2, Newspaper, PlayCircle, RotateCcw, X } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { SearchAnswer } from "@/components/search/search-answer";
import { ErrorState } from "@/components/common/error-state";
import { ModelSelector } from "@/components/chat/model-selector";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { useSearch } from "@/lib/hooks/use-search";
import { toolsApi } from "@/lib/api/endpoints";
import { useAuthStore } from "@/lib/stores/auth-store";
import { cn, hostFromUrl, truncate } from "@/lib/utils";
import type { SearchHit } from "@/lib/types";

type Vertical = "web" | "images" | "videos" | "news";

const VERTICALS: { id: Vertical; label: string; icon: typeof Globe }[] = [
  { id: "web", label: "Web", icon: Globe },
  { id: "images", label: "Images", icon: ImageIcon },
  { id: "videos", label: "Videos", icon: PlayCircle },
  { id: "news", label: "News", icon: Newspaper },
];

const SUGGESTIONS = [
  "What changed in Spring Boot 3.4?",
  "Current repo rate in India",
  "Best practices for SSE at scale",
  "Latest Next.js App Router changes",
];

export function SearchView({ initialQuery }: { initialQuery?: string }) {
  const user = useAuthStore((state) => state.user);
  const [vertical, setVertical] = useState<Vertical>("web");
  const [draft, setDraft] = useState(initialQuery ?? "");
  const [modelKey, setModelKey] = useState(user?.defaultModelKey ?? "auto");
  const { query, answer, sources, relatedQuestions, streaming, error, run, stop } = useSearch();
  const [hasRun, setHasRun] = useState(false);
  const [hits, setHits] = useState<SearchHit[]>([]);
  const [hitsQuery, setHitsQuery] = useState("");
  const [hitsLoading, setHitsLoading] = useState(false);
  const [hitsError, setHitsError] = useState<unknown>(null);
  const [lightbox, setLightbox] = useState<SearchHit | null>(null);

  useEffect(() => {
    if (initialQuery && initialQuery.trim()) {
      setHasRun(true);
      void run(initialQuery, modelKey);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const runMedia = async (value: string) => {
    const next = value.trim();
    if (!next) return;
    setHitsQuery(next);
    setHitsLoading(true);
    setHitsError(null);
    try {
      const result =
        vertical === "images"
          ? await toolsApi.images(next)
          : vertical === "videos"
            ? await toolsApi.videos(next)
            : await toolsApi.news(next);
      if (!result.success) throw new Error(result.error ?? "The search failed.");
      setHits(result.data ?? []);
    } catch (caught) {
      setHitsError(caught);
      setHits([]);
    } finally {
      setHitsLoading(false);
    }
  };

  const submit = async (value?: string) => {
    const next = (value ?? draft).trim();
    if (!next) return;
    setDraft(next);
    setHasRun(true);
    if (vertical === "web") {
      await run(next, modelKey);
    } else {
      await runMedia(next);
    }
  };

  const showLanding = !hasRun && !query && hits.length === 0;

  return (
    <>
      <PageHeader
        title="AI Search"
        subtitle={streaming ? "Retrieving sources…" : "Grounded answers with citations"}
      />

      <div className="flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-3xl px-4 py-6 md:px-6">
          <div className="mb-5 flex flex-wrap items-center gap-1.5">
            {VERTICALS.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => {
                  setVertical(item.id);
                  setHits([]);
                  setHitsError(null);
                }}
                className={cn(
                  "inline-flex items-center gap-1.5 rounded-pill border px-3 py-1.5 text-caption transition-colors",
                  vertical === item.id
                    ? "border-transparent bg-ink text-canvas"
                    : "border-hairline bg-surface text-muted hover:text-ink",
                )}
              >
                <item.icon className="size-3.5" strokeWidth={1.8} />
                {item.label}
              </button>
            ))}
          </div>

          {showLanding ? (
            <div className="py-6">
              <p className="text-caption uppercase tracking-[0.08em] text-soft">Ratvic search</p>
              <h2 className="mt-2 text-display font-normal tracking-tight text-ink">
                Ask the web.
                <br />
                Get an answer with receipts.
              </h2>
              <p className="mt-3 max-w-lg text-small text-muted">
                Queries go to a configured search API, the retrieved pages are read, and every claim in the
                answer carries the source it came from.
              </p>
              <div className="mt-7 grid gap-2 sm:grid-cols-2">
                {SUGGESTIONS.map((suggestion) => (
                  <button
                    key={suggestion}
                    type="button"
                    onClick={() => void submit(suggestion)}
                    className="rounded-card border border-hairline bg-surface px-3.5 py-3 text-left text-small text-muted transition-colors hover:border-soft/50 hover:text-ink"
                  >
                    {suggestion}
                  </button>
                ))}
              </div>
            </div>
          ) : vertical === "web" ? (
            <div className="space-y-6">
              <div>
                <h1 className="text-title font-medium text-ink">{query}</h1>
                <p className="mt-1 text-caption text-soft">
                  {streaming ? "Searching and reading sources…" : `${sources.length} sources retrieved`}
                </p>
              </div>

              {error ? <ErrorState error={error} onRetry={() => void submit(query)} /> : null}

              <SearchAnswer answer={answer} sources={sources} streaming={streaming} />

              {relatedQuestions.length > 0 && !streaming ? (
                <section>
                  <h2 className="text-caption font-medium uppercase tracking-[0.08em] text-soft">
                    Related questions
                  </h2>
                  <div className="mt-2.5 flex flex-wrap gap-2">
                    {relatedQuestions.map((question) => (
                      <button
                        key={question}
                        type="button"
                        onClick={() => void submit(question)}
                        className="rounded-pill border border-hairline bg-surface px-3 py-1.5 text-caption text-muted transition-colors hover:border-soft/50 hover:text-ink"
                      >
                        {question}
                      </button>
                    ))}
                  </div>
                </section>
              ) : null}

              {!streaming && answer ? (
                <Button variant="ghost" size="sm" onClick={() => void submit(query)} className="-ml-2">
                  <RotateCcw className="size-3.5" /> Search again
                </Button>
              ) : null}
            </div>
          ) : (
            <div className="space-y-4">
              <h1 className="text-title font-medium text-ink">{hitsQuery || draft}</h1>
              {hitsLoading ? (
                <p className="flex items-center gap-2 text-small text-soft">
                  <Loader2 className="size-3.5 animate-spin" /> Searching {vertical}…
                </p>
              ) : hitsError ? (
                <ErrorState error={hitsError} onRetry={() => void runMedia(hitsQuery)} />
              ) : hits.length === 0 ? (
                <p className="text-small text-muted">No results. Try a different query or vertical.</p>
              ) : vertical === "images" ? (
                <div className="grid grid-cols-2 gap-2 sm:grid-cols-3">
                  {hits.map((hit) => (
                    <button
                      key={`${hit.index}-${hit.url}`}
                      type="button"
                      onClick={() => setLightbox(hit)}
                      className="group overflow-hidden rounded-card border border-hairline bg-surface text-left"
                    >
                      {/* eslint-disable-next-line @next/next/no-img-element */}
                      <img
                        src={hit.thumbnailUrl ?? hit.mediaUrl ?? hit.url}
                        alt={hit.title}
                        loading="lazy"
                        referrerPolicy="no-referrer"
                        className="aspect-[4/3] w-full object-cover transition-transform duration-200 group-hover:scale-[1.02]"
                      />
                      <span className="block truncate px-2.5 py-2 text-caption text-muted">
                        {hit.domain || hostFromUrl(hit.url)}
                      </span>
                    </button>
                  ))}
                </div>
              ) : vertical === "videos" ? (
                <div className="grid gap-2 sm:grid-cols-2">
                  {hits.map((hit) => (
                    <a
                      key={`${hit.index}-${hit.url}`}
                      href={hit.url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="flex gap-2.5 rounded-card border border-hairline bg-surface p-2.5 hover:border-soft/50"
                    >
                      {hit.thumbnailUrl ? (
                        // eslint-disable-next-line @next/next/no-img-element
                        <img
                          src={hit.thumbnailUrl}
                          alt=""
                          loading="lazy"
                          referrerPolicy="no-referrer"
                          className="h-16 w-28 shrink-0 rounded-lg object-cover"
                        />
                      ) : null}
                      <span className="min-w-0">
                        <span className="line-clamp-2 text-small text-ink">{hit.title}</span>
                        <span className="mt-1 block truncate text-caption text-soft">
                          {hit.domain || hostFromUrl(hit.url)}
                        </span>
                      </span>
                    </a>
                  ))}
                </div>
              ) : (
                <div className="space-y-2">
                  {hits.map((hit) => (
                    <a
                      key={`${hit.index}-${hit.url}`}
                      href={hit.url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="block rounded-card border border-hairline bg-surface p-3.5 hover:border-soft/50"
                    >
                      <p className="text-small font-medium text-ink">{hit.title}</p>
                      <p className="mt-1 text-caption text-soft">
                        {hit.domain || hostFromUrl(hit.url)}
                        {hit.publishedAt ? ` · ${hit.publishedAt}` : ""}
                      </p>
                      {hit.snippet ? (
                        <p className="mt-1.5 text-caption leading-relaxed text-muted">
                          {truncate(hit.snippet, 220)}
                        </p>
                      ) : null}
                    </a>
                  ))}
                </div>
              )}
            </div>
          )}
        </div>
      </div>

      <div className="shrink-0 border-t border-hairline bg-canvas px-4 py-3 md:px-6">
        <div className="mx-auto w-full max-w-3xl">
          <div className="rounded-panel border border-hairline bg-surface px-3 py-2.5 shadow-subtle focus-within:border-soft/60">
            <div className="flex items-start gap-2">
              <Globe className="mt-2 size-4 shrink-0 text-soft" strokeWidth={1.7} />
              <Textarea
                value={draft}
                rows={1}
                placeholder={vertical === "web" ? "Ask a follow-up…" : `Search ${vertical}…`}
                onChange={(event) => setDraft(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === "Enter" && !event.shiftKey) {
                    event.preventDefault();
                    void submit();
                  }
                }}
                className="min-h-9 py-1.5"
                aria-label="Search query"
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
                  aria-label="Search"
                >
                  <ArrowUp className="size-4" />
                </Button>
              )}
            </div>
            <div className="mt-1.5 flex items-center justify-between">
              <ModelSelector value={modelKey} onChange={setModelKey} compact />
              <span className="text-caption text-soft">
                {streaming ? (
                  <span className="inline-flex items-center gap-1.5">
                    <Loader2 className="size-3 animate-spin" /> working
                  </span>
                ) : vertical === "web" ? (
                  "Answers cite the retrieved pages"
                ) : (
                  `${vertical} results via the search tool`
                )}
              </span>
            </div>
          </div>
        </div>
      </div>

      <DialogPrimitive.Root open={Boolean(lightbox)} onOpenChange={(open) => !open && setLightbox(null)}>
        <DialogPrimitive.Portal>
          <DialogPrimitive.Overlay className="fixed inset-0 z-50 bg-ink/60" />
          <DialogPrimitive.Content
            className="fixed inset-3 z-50 mx-auto flex max-w-4xl flex-col rounded-panel border border-hairline bg-surface p-2 shadow-raised"
            aria-describedby={undefined}
          >
            <div className="flex items-center justify-between px-1 pb-2">
              <DialogPrimitive.Title className="truncate text-caption text-muted">
                {lightbox?.title}
              </DialogPrimitive.Title>
              <DialogPrimitive.Close asChild>
                <Button variant="ghost" size="icon-sm" aria-label="Close image">
                  <X className="size-4" />
                </Button>
              </DialogPrimitive.Close>
            </div>
            {lightbox ? (
              // eslint-disable-next-line @next/next/no-img-element
              <img
                src={lightbox.mediaUrl ?? lightbox.url}
                alt={lightbox.title}
                referrerPolicy="no-referrer"
                className="max-h-[75vh] w-full rounded-lg bg-canvas object-contain"
              />
            ) : null}
          </DialogPrimitive.Content>
        </DialogPrimitive.Portal>
      </DialogPrimitive.Root>
    </>
  );
}
