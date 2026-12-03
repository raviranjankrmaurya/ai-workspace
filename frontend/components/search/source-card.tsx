"use client";

import { ExternalLink } from "lucide-react";
import type { Source } from "@/lib/types";
import { truncate } from "@/lib/utils";

export function SourceCard({ source }: { source: Source }) {
  return (
    <article
      id={`source-${source.index}`}
      className="scroll-mt-24 rounded-card border border-hairline bg-surface p-3.5 transition-colors hover:border-soft/45"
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
            {source.faviconUrl ? (
              // eslint-disable-next-line @next/next/no-img-element
              <img
                src={source.faviconUrl}
                alt=""
                width={12}
                height={12}
                className="size-3 rounded-[2px]"
                loading="lazy"
                referrerPolicy="no-referrer"
              />
            ) : null}
            <span className="truncate">{source.domain}</span>
            {source.publishedAt ? <span>· {source.publishedAt}</span> : null}
          </div>
          {source.snippet ? (
            <p className="mt-1.5 text-caption leading-relaxed text-muted">{truncate(source.snippet, 240)}</p>
          ) : null}
        </div>
      </div>
    </article>
  );
}
