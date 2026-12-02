import type { NextRequest } from "next/server";

/**
 * Same-origin API proxy.
 *
 * The browser always calls `/api/v1/...` on whatever host served the page, and this route forwards it
 * to the backend. That removes three classes of deployment failure in one move: CORS, mixed content
 * (an HTTPS preview page calling an HTTP API), and hostnames that only exist inside the Docker network.
 *
 * The upstream body is returned as a stream, so Server-Sent Events pass through unbuffered.
 */
export const dynamic = "force-dynamic";
export const runtime = "nodejs";
// Streaming answers can outlive the default function budget. 300s is the Pro ceiling; the Hobby plan
// caps it lower (60s), so very long answers may be cut there.
export const maxDuration = 300;

/**
 * Accepts either a full URL (http://backend:8080) or a bare host:port, which is what a platform
 * service reference such as Render's `hostport` injects.
 */
const BACKEND_URL = () => {
  const raw = (process.env.BACKEND_INTERNAL_URL ?? "http://localhost:8080").trim().replace(/\/$/, "");
  return /^https?:\/\//.test(raw) ? raw : `http://${raw}`;
};

const BROWSER_ONLY = new Set(["origin", "referer", "sec-fetch-site", "sec-fetch-mode", "sec-fetch-dest", "sec-fetch-user"]);

const HOP_BY_HOP = new Set([
  "connection",
  "keep-alive",
  "proxy-authenticate",
  "proxy-authorization",
  "te",
  "trailer",
  "transfer-encoding",
  "upgrade",
]);

async function proxy(request: NextRequest, context: { params: Promise<{ path: string[] }> }) {
  const { path } = await context.params;
  const search = new URL(request.url).search;
  const target = `${BACKEND_URL()}/api/${path.join("/")}${search}`;

  const headers = new Headers(request.headers);
  headers.delete("host");
  headers.delete("content-length");
  headers.delete("accept-encoding");
  // The proxy is the API's client, not the browser. Browsers attach `Origin` to same-origin POSTs,
  // and Spring Security's CORS processor rejects any Origin outside CORS_ALLOWED_ORIGINS with
  // "403 Invalid CORS request" — which is exactly what broke write requests behind a port preview.
  // Dropping the browser's provenance headers makes this a plain server-to-server call.
  for (const header of BROWSER_ONLY) {
    headers.delete(header);
  }
  for (const header of HOP_BY_HOP) {
    headers.delete(header);
  }

  const method = request.method.toUpperCase();
  const hasBody = method !== "GET" && method !== "HEAD";

  let upstream: Response;
  try {
    upstream = await fetch(target, {
      method,
      headers,
      body: hasBody ? request.body : undefined,
      redirect: "manual",
      // Required by undici when streaming a request body.
      duplex: "half",
    } as RequestInit & { duplex: "half" });
  } catch {
    return Response.json(
      {
        success: false,
        error: {
          code: "API_UNREACHABLE",
          message: `Ratvic could not reach the API at ${BACKEND_URL()}. Check that the backend container is running.`,
        },
      },
      { status: 502 },
    );
  }

  const responseHeaders = new Headers();
  upstream.headers.forEach((value, key) => {
    if (!HOP_BY_HOP.has(key.toLowerCase()) && key.toLowerCase() !== "content-encoding") {
      responseHeaders.set(key, value);
    }
  });
  // Set-Cookie must be copied one by one or the refresh cookie is lost.
  for (const cookie of upstream.headers.getSetCookie?.() ?? []) {
    responseHeaders.append("set-cookie", cookie);
  }
  responseHeaders.set("x-accel-buffering", "no");
  responseHeaders.set("cache-control", "no-store");

  return new Response(upstream.body, { status: upstream.status, headers: responseHeaders });
}

export const GET = proxy;
export const POST = proxy;
export const PUT = proxy;
export const PATCH = proxy;
export const DELETE = proxy;
export const OPTIONS = proxy;
export const HEAD = proxy;
