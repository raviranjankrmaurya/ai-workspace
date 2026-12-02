import { NextResponse } from "next/server";

/**
 * Proves the Next server can reach the backend: this runs server-side against
 * BACKEND_INTERNAL_URL, which is exactly what the /api proxy does for every request.
 */
export const dynamic = "force-dynamic";
export const runtime = "nodejs";

export async function GET() {
  const raw = (process.env.BACKEND_INTERNAL_URL ?? "http://localhost:8080").trim().replace(/\/$/, "");
  const backendUrl = /^https?:\/\//.test(raw) ? raw : `http://${raw}`;
  const startedAt = Date.now();
  try {
    const response = await fetch(`${backendUrl}/actuator/health`, {
      cache: "no-store",
      signal: AbortSignal.timeout(5000),
    });
    const body = await response.text();
    return NextResponse.json({
      backendUrl,
      reachable: response.ok,
      status: response.status,
      latencyMs: Date.now() - startedAt,
      health: safeJson(body),
    });
  } catch (error) {
    return NextResponse.json(
      {
        backendUrl,
        reachable: false,
        status: 0,
        latencyMs: Date.now() - startedAt,
        error: error instanceof Error ? error.message : String(error),
      },
      { status: 200 },
    );
  }
}

function safeJson(text: string) {
  try {
    return JSON.parse(text);
  } catch {
    return text.slice(0, 200);
  }
}
