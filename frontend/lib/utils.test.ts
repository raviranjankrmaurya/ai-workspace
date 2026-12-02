import { describe, expect, it } from "vitest";
import { hostFromUrl, pluralize, truncate } from "./utils";

describe("hostFromUrl", () => {
  it("strips the www prefix", () => {
    expect(hostFromUrl("https://www.spring.io/blog")).toBe("spring.io");
  });

  it("returns the input when the URL is invalid", () => {
    expect(hostFromUrl("not a url")).toBe("not a url");
  });
});

describe("truncate", () => {
  it("adds an ellipsis past the limit", () => {
    expect(truncate("abcdefghij", 5)).toBe("abcd…");
  });

  it("keeps short strings unchanged", () => {
    expect(truncate("abc", 5)).toBe("abc");
  });
});

describe("pluralize", () => {
  it("selects the singular form for one", () => {
    expect(pluralize(1, "source")).toBe("source");
    expect(pluralize(3, "source")).toBe("sources");
  });
});
