import { afterEach, describe, expect, it, vi } from "vitest";
import { ApiError, apiFetch } from "./client";

const originalFetch = global.fetch;

afterEach(() => {
  global.fetch = originalFetch;
  vi.restoreAllMocks();
});

describe("apiFetch", () => {
  it("turns a transport failure into an actionable network error", async () => {
    global.fetch = vi.fn().mockRejectedValue(new TypeError("Failed to fetch"));

    await expect(apiFetch("/api/v1/auth/me")).rejects.toMatchObject({
      name: "ApiError",
      code: "NETWORK_ERROR",
      status: 0,
    });

    const error = (await apiFetch("/api/v1/auth/me").catch((caught) => caught)) as ApiError;
    expect(error).toBeInstanceOf(ApiError);
    expect(error.message).toContain("Cannot reach the Ratvic API");
    expect(error.message).toContain("/api proxy");
  });

  it("surfaces the API error envelope with its code", async () => {
    global.fetch = vi.fn().mockResolvedValue(
      new Response(
        JSON.stringify({ success: false, error: { code: "PROVIDER_NOT_CONFIGURED", message: "No key" } }),
        { status: 503, headers: { "Content-Type": "application/json" } },
      ),
    );

    await expect(apiFetch("/api/v1/chat/conversations")).rejects.toMatchObject({
      code: "PROVIDER_NOT_CONFIGURED",
      status: 503,
      message: "No key",
    });
  });

  it("returns the unwrapped data on success", async () => {
    global.fetch = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ success: true, data: { id: "c1" } }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );

    await expect(apiFetch("/api/v1/chat/conversations/c1")).resolves.toEqual({ id: "c1" });
  });
});
