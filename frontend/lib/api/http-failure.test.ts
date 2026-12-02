import { describe, expect, it } from "vitest";
import { describeHttpFailure } from "./client";

describe("describeHttpFailure", () => {
  it("explains a 403 that is not Ratvic's JSON envelope", () => {
    const message = describeHttpFailure(403, "/api/v1/auth/register", "<html><body>Forbidden</body></html>");
    expect(message).toContain("HTTP 403");
    expect(message).toContain("proxy in front of the app");
    expect(message).toContain("Forbidden");
    expect(message).not.toContain("<html>");
  });

  it("names the CORS rejection when Spring refuses the Origin", () => {
    const message = describeHttpFailure(403, "/api/v1/auth/login", "Invalid CORS request");
    expect(message).toContain("CORS filter");
    expect(message).toContain("/diagnose");
  });

  it("flags a proxy rejecting a large body", () => {
    expect(describeHttpFailure(413, "/api/v1/tools/document_create", "")).toContain("too large");
  });

  it("keeps a generic explanation for other statuses", () => {
    const message = describeHttpFailure(502, "/api/v1/models", "Bad gateway");
    expect(message).toContain("HTTP 502");
    expect(message).toContain("Bad gateway");
  });
});
