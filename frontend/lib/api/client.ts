import type { AuthSession, User } from "../types";
import { useAuthStore } from "../stores/auth-store";

/**
 * Empty base means "same origin": requests go to `/api/...` and the Next route handler proxies them to
 * the backend. Set NEXT_PUBLIC_API_BASE_URL only to call a different origin directly.
 */
export const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL?.replace(/\/$/, "") ?? "";

export const API_DESCRIPTION = API_BASE_URL || "this origin (/api proxy)";

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly details?: Record<string, unknown>;

  constructor(status: number, code: string, message: string, details?: Record<string, unknown>) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.details = details;
  }

  get isConfigurationError(): boolean {
    return this.code === "PROVIDER_NOT_CONFIGURED";
  }
}

interface ApiEnvelope<T> {
  success: boolean;
  data: T;
  error?: { code: string; message: string; details?: Record<string, unknown> };
  meta?: { page: number; size: number; total: number; totalPages: number };
}

let refreshInFlight: Promise<string | null> | null = null;

async function refreshAccessToken(): Promise<string | null> {
  if (!refreshInFlight) {
    refreshInFlight = (async () => {
      try {
        const response = await fetch(`${API_BASE_URL}/api/v1/auth/refresh`, {
          method: "POST",
          credentials: "include",
          headers: { Accept: "application/json" },
        });
        if (!response.ok) {
          useAuthStore.getState().clear();
          return null;
        }
        const payload = (await response.json()) as ApiEnvelope<AuthSession>;
        if (!payload.success) return null;
        useAuthStore.getState().setSession(payload.data);
        return payload.data.accessToken;
      } catch {
        return null;
      } finally {
        refreshInFlight = null;
      }
    })();
  }
  return refreshInFlight;
}

export async function apiFetch<T>(
  path: string,
  init: RequestInit = {},
  options: { retryOnUnauthorized?: boolean } = {},
): Promise<T> {
  const { retryOnUnauthorized = true } = options;
  const token = useAuthStore.getState().accessToken;
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  // FormData must keep the browser's multipart boundary, so never set Content-Type for it.
  const isFormData = typeof FormData !== "undefined" && init.body instanceof FormData;
  if (init.body && !isFormData && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }
  if (token) headers.set("Authorization", `Bearer ${token}`);

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...init,
      headers,
      credentials: "include",
    });
  } catch {
    throw new ApiError(
      0,
      "NETWORK_ERROR",
      `Cannot reach the Ratvic API (${API_DESCRIPTION}). If you are using a forwarded or preview URL, ` +
        "the frontend proxies /api to the backend — make sure the backend container is running and " +
        "BACKEND_INTERNAL_URL points at it.",
    );
  }

  if (response.status === 401 && retryOnUnauthorized) {
    const refreshed = await refreshAccessToken();
    if (refreshed) return apiFetch<T>(path, init, { retryOnUnauthorized: false });
  }

  const text = await response.text();
  let payload: ApiEnvelope<T> | null = null;
  try {
    payload = text ? (JSON.parse(text) as ApiEnvelope<T>) : null;
  } catch {
    // A non-JSON body means something in front of the API answered — a proxy, a gateway or an
    // ingress. Surface that instead of a generic "unexpected error".
    throw new ApiError(
      response.status,
      "NON_JSON_RESPONSE",
      describeHttpFailure(response.status, path, text),
    );
  }

  if (!response.ok || !payload || payload.success === false) {
    const error = payload?.error;
    throw new ApiError(
      response.status,
      error?.code ?? "REQUEST_FAILED",
      error?.message ?? "The request failed. Please try again.",
      error?.details,
    );
  }
  return payload.data;
}

/** Builds a human-readable diagnosis for a non-JSON HTTP response. */
export function describeHttpFailure(status: number, path: string, body: string): string {
  const snippet = body.replace(/<[^>]*>/g, " ").replace(/\s+/g, " ").trim().slice(0, 160);
  const base = `The API returned HTTP ${status} for ${path} with a non-JSON body`;
  if (/invalid cors request/i.test(body)) {
    return `${base}. Ratvic's CORS filter refused the Origin header; the same-origin proxy must strip it. ` +
      `Open /diagnose to confirm.` + (snippet ? ` Response: ${snippet}` : "");
  }
  if (status === 403) {
    return `${base}. A 403 that is not Ratvic's JSON error usually comes from a proxy in front of the app ` +
      `(port preview, ingress or corporate gateway) blocking the request. Open /diagnose to confirm.` +
      (snippet ? ` Response: ${snippet}` : "");
  }
  if (status === 413) {
    return `${base}. The request body was rejected as too large by a proxy in front of the app.`;
  }
  return `${base}.${snippet ? ` Response: ${snippet}` : ""}`;
}

export async function apiFetchPage<T>(path: string): Promise<{ data: T; meta?: ApiEnvelope<T>["meta"] }> {
  const token = useAuthStore.getState().accessToken;
  const headers = new Headers({ Accept: "application/json" });
  if (token) headers.set("Authorization", `Bearer ${token}`);
  const response = await fetch(`${API_BASE_URL}${path}`, { headers, credentials: "include" });
  const payload = (await response.json()) as ApiEnvelope<T>;
  if (!response.ok || !payload.success) {
    throw new ApiError(
      response.status,
      payload?.error?.code ?? "REQUEST_FAILED",
      payload?.error?.message ?? "The request failed.",
    );
  }
  return { data: payload.data, meta: payload.meta };
}

export { refreshAccessToken };

export async function logoutRequest(): Promise<void> {
  await fetch(`${API_BASE_URL}/api/v1/auth/logout`, {
    method: "POST",
    credentials: "include",
    headers: { Accept: "application/json" },
  });
  useAuthStore.getState().clear();
}

export function currentUser(): User | null {
  return useAuthStore.getState().user;
}
