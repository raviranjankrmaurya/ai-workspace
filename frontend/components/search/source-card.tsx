"use client";

import { useState } from "react";
import { ExternalLink } from "lucide-react";
import type { Source } from "@/lib/types";

/** Favicon with a deterministic letter fallback, so a source never renders a broken image. */
function SourceFavicon({ domain, faviconUrl }: { domain: string; faviconUrl: string | null }) {
  const [failed, setFailed] = useState(false);
  const src = faviconUrl || `https://www.google.com/s2/favicons?domain=${encodeURIComponent(domain)}&sz=64`;
  const letter = (domain.replace(/^www\./, "")[0] ?? "?").toUpperCase();

  if (failed) {
    return (
      <span className="flex size-4 shrink-0 items-center justify-center rounded-[4px] bg-surface-muted text-[9px] font-medium uppercase text-muted">
        {letter}
      </span>
    );
  }
  return (
    // eslint-disable-next-line @next/next/no-img-element
    <img
      src={src}
      alt=""
      width={16}
      height={16}
      className="size-4 shrink-0 rounded-[4px] border border-hairline bg-surface object-contain"
      loading="lazy"
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
    />
  );
}

export function SourceCard({ source }: { source: Source }) {
  return (
    <article
      id={`source-${source.index}`}
      className="card-lift scroll-mt-24 rounded-card border border-hairline bg-surface p-3.5"
    >
      <div className="flex items-start gap-2.5">
        <span className="mt-0.5 flex size-5 shrink-0 items-center justify-center rounded-[6px] bg-surface-muted text-caption font-medium text-muted">
          {source.index}
        </span>
        <div className="min-w-0 flex-1">
          <a
            href={source.url}
            target="_blank"
            rel="noopener noreferrer"
            className="group inline-flex items-start gap-1.5 text-small font-medium text-ink hover:text-accent"
          >
            <span className="line-clamp-2">{source.title || source.domain}</span>
            <ExternalLink className="mt-0.5 size-3 shrink-0 text-soft group-hover:text-accent" />
          </a>
          <div className="mt-1 flex items-center gap-1.5 text-caption text-soft">
            <SourceFavicon domain={source.domain} faviconUrl={source.faviconUrl} />
            <span className="truncate">{source.domain}</span>
            {source.publishedAt ? <span className="truncate">· {source.publishedAt}</span> : null}
          </div>
          {source.snippet ? (
            <p className="mt-1.5 line-clamp-2 text-caption leading-relaxed text-muted">{source.snippet}</p>
          ) : null}
        </div>
      </div>
    </article>
  );
}
