"use client";

import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { Compass, ExternalLink, RefreshCw } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { ErrorState } from "@/components/common/error-state";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { discoverApi } from "@/lib/api/endpoints";
import { cn, formatRelativeTime, truncate } from "@/lib/utils";

const TOPICS = ["top", "technology", "ai", "business", "science", "sports", "india", "world"];

/** Story thumbnail with a gradient fallback, so a blocked or dead image never shows a broken icon. */
function StoryImage({ src, title }: { src: string | null; title: string }) {
  const [failed, setFailed] = useState(false);
  if (!src || failed) {
    return (
      <div className="flex h-36 w-full flex-col items-center justify-center gap-1.5 bg-gradient-to-br from-surface-muted to-canvas">
        <span className="text-[22px] font-medium uppercase tracking-[0.18em] text-soft">
          {title.slice(0, 2)}
        </span>
        <span className="px-4 text-center text-[10px] uppercase tracking-[0.16em] text-soft/80">
          image unavailable
        </span>
      </div>
    );
  }
  return (
    // eslint-disable-next-line @next/next/no-img-element
    <img
      src={src}
      alt=""
      loading="lazy"
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
      className="h-36 w-full object-cover transition-transform duration-300 group-hover:scale-[1.02]"
    />
  );
}

export default function DiscoverPage() {
  const [topic, setTopic] = useState("top");
  const { data, isLoading, error, refetch, isFetching } = useQuery({
    queryKey: ["discover", topic],
    queryFn: () => discoverApi.feed(topic, 12),
    retry: false,
  });

  return (
    <>
      <PageHeader
        title="Discover"
        subtitle={data ? `${data.items.length} stories · ${data.provider} · live` : "Live headlines from your search provider"}
        actions={
          <Button variant="ghost" size="icon" aria-label="Refresh feed" onClick={() => void refetch()}>
            <RefreshCw className={cn("size-4", isFetching && "animate-spin")} />
          </Button>
        }
      />

      <div className="flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-5xl px-4 py-6 md:px-6">
          <div className="flex flex-wrap gap-1.5">
            {TOPICS.map((item) => (
              <button
                key={item}
                type="button"
                onClick={() => setTopic(item)}
                className={cn(
                  "rounded-pill border px-3 py-1.5 text-caption capitalize transition-colors",
                  topic === item
                    ? "border-transparent bg-ink text-canvas"
                    : "border-hairline bg-surface text-muted hover:text-ink",
                )}
              >
                {item}
              </button>
            ))}
          </div>

          {isLoading ? (
            <div className="stagger mt-6 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {Array.from({ length: 6 }).map((_, index) => (
                <Skeleton key={index} className="h-52 w-full skeleton-shimmer" />
              ))}
            </div>
          ) : error ? (
            <div className="mt-6">
              <ErrorState error={error} onRetry={() => void refetch()} title="Could not load Discover" />
            </div>
          ) : (data?.items.length ?? 0) === 0 ? (
            <div className="mt-10 flex flex-col items-center text-center">
              <Compass className="size-6 text-soft" />
              <p className="mt-3 text-small text-muted">
                No stories for this topic right now. Try another topic or refresh.
              </p>
            </div>
          ) : (
            <div className="stagger mt-6 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              {(data?.items ?? []).map((item) => (
                <article
                  key={item.url}
                  className="card-lift group flex flex-col overflow-hidden rounded-card border border-hairline bg-surface"
                >
                  <StoryImage src={item.thumbnailUrl ?? item.mediaUrl} title={item.title} />
                  <div className="flex flex-1 flex-col p-3.5">
                    <a
                      href={item.url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="line-clamp-2 text-small font-medium text-ink hover:text-accent"
                    >
                      {item.title}
                    </a>
                    {item.snippet ? (
                      <p className="mt-1.5 line-clamp-2 text-caption text-muted">{truncate(item.snippet, 140)}</p>
                    ) : null}
                    <div className="mt-auto flex items-center justify-between pt-3 text-caption text-soft">
                      <span className="truncate">{item.domain}</span>
                      <span className="flex items-center gap-2">
                        {item.publishedAt ? <span>{formatRelativeTime(item.publishedAt) || item.publishedAt}</span> : null}
                        <ExternalLink className="size-3" />
                      </span>
                    </div>
                  </div>
                </article>
              ))}
            </div>
          )}

          <p className="mt-6 text-caption text-soft">
            Headlines come from the configured search provider, not a curated list.{" "}
            <Link href="/" className="text-accent hover:underline">
              Ask about a story →
            </Link>
          </p>
        </div>
      </div>
    </>
  );
}
