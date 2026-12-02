"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { CheckCircle2, Loader2, XCircle } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";

interface CheckResult {
  name: string;
  detail: string;
  status: number;
  ok: boolean;
  hint?: string;
}

async function probe(
  name: string,
  path: string,
  init: RequestInit,
  expected: number[],
): Promise<CheckResult> {
  const startedAt = Date.now();
  try {
    const response = await fetch(path, { ...init, credentials: "include", cache: "no-store" });
    const text = await response.text();
    const contentType = response.headers.get("content-type") ?? "";
    const json = contentType.includes("json");
    const ms = Date.now() - startedAt;
    const ok = expected.includes(response.status) && json;
    const corsRejected = /invalid cors request/i.test(text);
    return {
      name,
      status: response.status,
      ok,
      detail: `${response.status} · ${contentType || "no content-type"} · ${ms} ms` +
        (json ? "" : ` · body: ${text.replace(/<[^>]*>/g, " ").replace(/\s+/g, " ").trim().slice(0, 90)}`),
      hint: ok
        ? undefined
        : corsRejected
          ? "Spring rejected the Origin header (CORS_ALLOWED_ORIGINS). The frontend proxy must strip Origin " +
            "for same-origin calls — rebuild the frontend image if you are on an older build."
          : json
            ? `Unexpected status ${response.status}. Check the backend logs.`
            : "The body is not JSON, so a proxy in front of the app answered instead of Ratvic.",
    };
  } catch (error) {
    return {
      name,
      status: 0,
      ok: false,
      detail: error instanceof Error ? error.message : String(error),
      hint: "The request never reached the server.",
    };
  }
}

export default function DiagnosePage() {
  const [results, setResults] = useState<CheckResult[]>([]);
  const [health, setHealth] = useState<Record<string, unknown> | null>(null);
  const [running, setRunning] = useState(true);

  const run = useCallback(async () => {
    setRunning(true);
    const collected: CheckResult[] = [];
    collected.push(await probe("GET /api/v1/models (expects 401 without a token)", "/api/v1/models", { method: "GET" }, [401]));
    collected.push(
      await probe(
        "POST /api/v1/auth/login with wrong credentials (expects 401)",
        "/api/v1/auth/login",
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ email: "diagnose@example.com", password: "not-the-password" }),
        },
        [401],
      ),
    );
    collected.push(
      await probe(
        "POST /api/v1/tools/document_create without a token (expects 401)",
        "/api/v1/tools/document_create",
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ format: "pdf", title: "probe" }),
        },
        [401],
      ),
    );
    setResults(collected);
    try {
      const response = await fetch("/api/health-check", { cache: "no-store" });
      setHealth(await response.json());
    } catch {
      setHealth({ reachable: false, error: "The frontend could not call its own /api/health-check route." });
    }
    setRunning(false);
  }, []);

  useEffect(() => {
    void run();
  }, [run]);

  const backend = health as { reachable?: boolean; backendUrl?: string; status?: number; latencyMs?: number } | null;
  const postBlocked = results.some((result) => !result.ok && result.status === 403);
  const corsRejected = results.some((result) => /invalid cors request/i.test(result.detail));

  return (
    <div className="mx-auto w-full max-w-2xl px-5 py-10">
      <p className="text-caption uppercase tracking-[0.08em] text-soft">Ratvic diagnostics</p>
      <h1 className="mt-2 text-headline font-medium tracking-tight text-ink">Connection check</h1>
      <p className="mt-2 text-small text-muted">
        These calls go from this browser to the app on this origin, exactly like the login form. The last
        row is a server-side call from the frontend to the backend.
      </p>

      <div className="mt-6 space-y-2">
        <div className="hairline-card flex items-center justify-between px-3.5 py-2.5">
          <div>
            <p className="text-small text-ink">Frontend → backend (server side)</p>
            <p className="text-caption text-soft">
              {backend?.backendUrl ?? "checking…"}
              {backend?.latencyMs !== undefined ? ` · ${backend.latencyMs} ms` : ""}
            </p>
          </div>
          {running && !backend ? (
            <Loader2 className="size-4 animate-spin text-soft" />
          ) : backend?.reachable ? (
            <Badge tone="success">reachable</Badge>
          ) : (
            <Badge tone="danger">unreachable</Badge>
          )}
        </div>

        {results.map((result) => (
          <div key={result.name} className="hairline-card px-3.5 py-2.5">
            <div className="flex items-start gap-2.5">
              {result.ok ? (
                <CheckCircle2 className="mt-0.5 size-4 shrink-0 text-success" />
              ) : (
                <XCircle className="mt-0.5 size-4 shrink-0 text-danger" />
              )}
              <div className="min-w-0 flex-1">
                <p className="text-small text-ink">{result.name}</p>
                <p className="text-caption text-soft">{result.detail}</p>
                {result.hint ? <p className="mt-1 text-caption text-danger">{result.hint}</p> : null}
              </div>
            </div>
          </div>
        ))}
        {running ? (
          <p className="flex items-center gap-2 text-caption text-soft">
            <Loader2 className="size-3.5 animate-spin" /> running checks…
          </p>
        ) : null}
      </div>

      {corsRejected ? (
        <div className="mt-5 rounded-card border border-danger/25 bg-danger/[0.04] px-4 py-3.5 text-small">
          <p className="font-medium text-ink">The backend rejected the Origin header (CORS)</p>
          <p className="mt-1 text-muted">
            The request reached Ratvic&apos;s API, but Spring&apos;s CORS filter refused the <code>Origin</code>{" "}
            header. Through the same-origin proxy that header must be dropped; rebuild the frontend image, or
            add this origin to <code>CORS_ALLOWED_ORIGINS</code> if you call the API directly.
          </p>
        </div>
      ) : null}

      {postBlocked && !corsRejected ? (
        <div className="mt-5 rounded-card border border-danger/25 bg-danger/[0.04] px-4 py-3.5 text-small">
          <p className="font-medium text-ink">POST requests are being blocked before they reach Ratvic</p>
          <p className="mt-1 text-muted">
            A 403 without Ratvic&apos;s JSON body means the port preview (Cloud Shell, Codespaces, a tunnel or
            an ingress) is rejecting write requests. Workarounds:
          </p>
          <ul className="mt-2 space-y-1 text-caption text-muted">
            <li>· Tunnel the port to your machine and use <code>http://localhost:3000</code>:</li>
            <li className="pl-3 font-mono text-[11px] text-soft">
              gcloud cloud-shell ssh --ssh-flag=&quot;-L 3000:localhost:3000&quot;
            </li>
            <li>· Or run the stack on a VM / host where you open the port directly.</li>
            <li>· Or point the frontend at a backend you expose over HTTPS and set both CORS values.</li>
          </ul>
        </div>
      ) : null}

      <div className="mt-6 flex items-center gap-2">
        <Button variant="secondary" onClick={() => void run()} disabled={running}>
          {running ? <Loader2 className="size-4 animate-spin" /> : null} Run again
        </Button>
        <Button variant="ghost" asChild>
          <Link href="/login">Back to sign in</Link>
        </Button>
      </div>

      <p className={cn("mt-6 text-caption text-soft")}>
        Nothing here needs an account. A healthy result is: 401 JSON on every row and a reachable backend.
      </p>
    </div>
  );
}
