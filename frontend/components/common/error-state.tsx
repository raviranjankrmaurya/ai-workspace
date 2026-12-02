"use client";

import Link from "next/link";
import { AlertTriangle, RotateCcw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api/client";

export function ErrorState({
  error,
  onRetry,
  title,
}: {
  error: unknown;
  onRetry?: () => void;
  title?: string;
}) {
  const isApiError = error instanceof ApiError;
  const configurationIssue = isApiError && error.isConfigurationError;
  const networkIssue = isApiError && (error.code === "NETWORK_ERROR" || error.code === "API_UNREACHABLE");
  const proxyIssue = isApiError && error.code === "NON_JSON_RESPONSE";
  const heading = title ?? (configurationIssue ? "Provider not configured" : "Something went wrong");
  const message = isApiError ? error.message : "An unexpected error occurred.";

  return (
    <div
      role="alert"
      className="rounded-card border border-danger/25 bg-danger/[0.04] px-4 py-3.5 text-small"
    >
      <div className="flex items-start gap-2.5">
        <AlertTriangle className="mt-0.5 size-4 shrink-0 text-danger" strokeWidth={1.8} />
        <div className="min-w-0 flex-1">
          <p className="font-medium text-ink">{heading}</p>
          <p className="mt-0.5 text-muted">{message}</p>
          {proxyIssue ? (
            <p className="mt-1.5 text-caption text-soft">
              <Link href="/diagnose" className="text-accent hover:underline">
                Open the connection check
              </Link>{" "}
              to see which hop is answering with a non-JSON error.
            </p>
          ) : null}
          {networkIssue ? (
            <p className="mt-1.5 text-caption text-soft">
              Open the app through the same host as the API, or set <code>BACKEND_INTERNAL_URL</code> on the
              frontend container so its <code>/api</code> proxy can reach the backend.
            </p>
          ) : null}
          {configurationIssue ? (
            <p className="mt-1.5 text-caption text-soft">
              Add the provider credentials to the backend environment (see <code>.env.example</code>) and
              restart the API. The workspace never fabricates model or search output.
            </p>
          ) : null}
          {onRetry ? (
            <Button variant="ghost" size="sm" className="mt-2 -ml-2" onClick={onRetry}>
              <RotateCcw className="size-3.5" /> Retry
            </Button>
          ) : null}
        </div>
      </div>
    </div>
  );
}
