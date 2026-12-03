"use client";

import { useState } from "react";
import Link from "next/link";
import { AlertTriangle, ChevronDown, RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api/client";
import { cn } from "@/lib/utils";

/** One short sentence the user can act on; the provider's raw text lives behind "Details". */
function summarise(message: string): { short: string; detail?: string } {
  const trimmed = message.trim();
  const lower = trimmed.toLowerCase();
  if (lower.includes("no longer available") || lower.includes("model_not_found")) {
    return {
      short: "That model was retired by the provider. Pick another model and try again.",
      detail: trimmed,
    };
  }
  const firstSentence = trimmed.split(/(?<=[.!?])\s/)[0] ?? trimmed;
  if (firstSentence.length > 140) {
    return { short: firstSentence.slice(0, 137).trimEnd() + "…", detail: trimmed };
  }
  return { short: firstSentence, detail: trimmed.length > firstSentence.length + 20 ? trimmed : undefined };
}

export function ErrorState({
  error,
  onRetry,
  title,
  compact = false,
}: {
  error: unknown;
  onRetry?: () => void;
  title?: string;
  compact?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const isApiError = error instanceof ApiError;
  const configurationIssue = isApiError && error.isConfigurationError;
  const networkIssue = isApiError && (error.code === "NETWORK_ERROR" || error.code === "API_UNREACHABLE");
  const heading = title ?? (configurationIssue ? "Provider not configured" : "Something went wrong");
  const raw = isApiError ? error.message : "An unexpected error occurred.";
  const { short, detail } = summarise(raw);

  return (
    <div
      role="alert"
      className={cn("rounded-card border border-danger/25 bg-danger/[0.04]", compact ? "px-3 py-2" : "px-3.5 py-3")}
    >
      <div className="flex items-start gap-2.5">
        <AlertTriangle className="mt-0.5 size-4 shrink-0 text-danger" strokeWidth={1.8} />
        <div className="min-w-0 flex-1">
          <p className="text-small font-medium text-ink">{heading}</p>
          <p className="mt-0.5 text-small leading-snug text-muted">{short}</p>

          {networkIssue ? (
            <p className="mt-1 text-caption text-soft">
              <Link href="/diagnose" className="text-accent hover:underline">
                Connection check
              </Link>
            </p>
          ) : null}

          {detail ? (
            <>
              <button
                type="button"
                onClick={() => setOpen((value) => !value)}
                className="mt-1 inline-flex items-center gap-1 text-caption text-soft transition-colors hover:text-ink"
                aria-expanded={open}
              >
                Details
                <ChevronDown className={cn("size-3 transition-transform", open && "rotate-180")} />
              </button>
              {open ? (
                <pre className="mt-1.5 max-h-40 overflow-auto whitespace-pre-wrap break-words rounded-md bg-ink/[0.04] p-2 text-[11px] leading-relaxed text-soft">
                  {detail}
                </pre>
              ) : null}
            </>
          ) : null}

          {onRetry ? (
            <Button variant="ghost" size="sm" className="mt-1.5 -ml-2 h-7" onClick={onRetry}>
              <RotateCcw className="size-3.5" /> Retry
            </Button>
          ) : null}
        </div>
      </div>
    </div>
  );
}
