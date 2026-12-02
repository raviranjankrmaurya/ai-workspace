"use client";

import { Globe } from "lucide-react";
import { Markdown } from "@/components/chat/markdown";
import { SourceCard } from "@/components/search/source-card";
import { linkifyCitations } from "@/lib/citations";
import type { Source } from "@/lib/types";

export function SearchAnswer({
  answer,
  sources,
  streaming,
}: {
  answer: string;
  sources: Source[];
  streaming: boolean;
}) {
  if (!answer && !streaming) return null;

  return (
    <div className="space-y-6">
      <div className="hairline-card p-5">
        <div className="flex items-center gap-2 text-caption text-soft">
          <span className="flex size-5 items-center justify-center rounded-[6px] bg-ink">
            <span className="size-1.5 rounded-[1px] bg-canvas" />
          </span>
          <span>Answer</span>
          {streaming ? <span>· streaming…</span> : <span>· {sources.length} sources</span>}
        </div>
        <div className="mt-3">
          {answer ? (
            <Markdown content={linkifyCitations(answer, sources)} />
          ) : (
            <p className="flex items-center gap-1.5 text-small text-soft">
              Searching the web and reading sources
              <span className="inline-block h-3 w-[2px] animate-caret bg-soft" />
            </p>
          )}
        </div>
      </div>

      {sources.length > 0 ? (
        <section>
          <h2 className="flex items-center gap-2 text-caption font-medium uppercase tracking-[0.08em] text-soft">
            <Globe className="size-3.5" strokeWidth={1.7} /> Sources
          </h2>
          <div className="mt-2.5 grid gap-2">
            {sources.map((source) => (
              <SourceCard key={source.index} source={source} />
            ))}
          </div>
        </section>
      ) : null}
    </div>
  );
}
