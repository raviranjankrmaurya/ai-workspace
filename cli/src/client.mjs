import { createSseParser } from "./sse.mjs";

export class RatvicError extends Error {
  constructor(status, code, message) {
    super(message);
    this.name = "RatvicError";
    this.status = status;
    this.code = code;
  }
}

export class RatvicClient {
  constructor(config, { onSessionChange } = {}) {
    this.config = config;
    this.onSessionChange = onSessionChange ?? (() => {});
  }

  get baseUrl() {
    return this.config.baseUrl.replace(/\/$/, "");
  }

  headers(extra = {}) {
    const headers = { Accept: "application/json", ...extra };
    if (this.config.accessToken) headers.Authorization = `Bearer ${this.config.accessToken}`;
    return headers;
  }

  async request(path, { method = "GET", body, retry = true } = {}) {
    const response = await fetch(`${this.baseUrl}${path}`, {
      method,
      headers: this.headers(body ? { "Content-Type": "application/json" } : {}),
      body: body ? JSON.stringify(body) : undefined,
    });

    if (response.status === 401 && retry && (await this.refresh())) {
      return this.request(path, { method, body, retry: false });
    }

    const text = await response.text();
    const payload = text ? safeJson(text) : null;
    if (!response.ok || (payload && payload.success === false)) {
      throw new RatvicError(
        response.status,
        payload?.error?.code ?? "REQUEST_FAILED",
        payload?.error?.message ?? `Request failed with ${response.status}`,
      );
    }
    return payload ? payload.data : null;
  }

  async login(email, password) {
    const response = await fetch(`${this.baseUrl}/api/v1/auth/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json", Accept: "application/json" },
      body: JSON.stringify({ email, password }),
    });
    const payload = safeJson(await response.text());
    if (!response.ok || payload?.success === false) {
      throw new RatvicError(response.status, payload?.error?.code ?? "LOGIN_FAILED",
        payload?.error?.message ?? "Login failed.");
    }
    const cookie = readRefreshCookie(response.headers);
    await this.applySession(payload.data.accessToken, cookie, email);
    return payload.data.user;
  }

  async refresh() {
    if (!this.config.refreshCookie) return false;
    try {
      const response = await fetch(`${this.baseUrl}/api/v1/auth/refresh`, {
        method: "POST",
        headers: { Accept: "application/json", Cookie: `ratvic_refresh=${this.config.refreshCookie}` },
      });
      if (!response.ok) return false;
      const payload = safeJson(await response.text());
      if (!payload?.success) return false;
      await this.applySession(payload.data.accessToken, readRefreshCookie(response.headers) ?? this.config.refreshCookie,
        this.config.email);
      return true;
    } catch {
      return false;
    }
  }

  async applySession(accessToken, refreshCookie, email) {
    this.config.accessToken = accessToken;
    if (refreshCookie) this.config.refreshCookie = refreshCookie;
    this.config.email = email ?? this.config.email;
    await this.onSessionChange(this.config);
  }

  /** Streams one chat or search turn, invoking callbacks as events arrive. */
  async stream(path, body, handlers) {
    const response = await fetch(`${this.baseUrl}${path}`, {
      method: "POST",
      headers: this.headers({ "Content-Type": "application/json", Accept: "text/event-stream" }),
      body: JSON.stringify(body),
    });
    if (!response.ok) {
      const text = await response.text();
      const payload = safeJson(text);
      throw new RatvicError(response.status, payload?.error?.code ?? "STREAM_FAILED",
        payload?.error?.message ?? `Stream failed with ${response.status}`);
    }
    if (!response.body) throw new RatvicError(500, "STREAM_FAILED", "Empty response body.");

    const parser = createSseParser((event, data) => handlers[event]?.(data));
    const decoder = new TextDecoder();
    for await (const chunk of response.body) {
      parser.push(decoder.decode(chunk, { stream: true }));
    }
    parser.flush();
  }
}

export function readRefreshCookie(headers) {
  const raw = headers.getSetCookie?.() ?? [];
  for (const cookie of raw) {
    const match = /ratvic_refresh=([^;]+)/.exec(cookie);
    if (match) return match[1];
  }
  const single = headers.get("set-cookie");
  if (single) {
    const match = /ratvic_refresh=([^;]+)/.exec(single);
    if (match) return match[1];
  }
  return null;
}

function safeJson(text) {
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}
