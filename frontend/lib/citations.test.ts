import { describe, expect, it } from "vitest";
import { linkifyCitations, splitAnswerByCitations, sourceForMarker } from "./citations";
import type { Citation, Source } from "./types";

const sources: Source[] = [
  {
    index: 1,
    title: "Spring Boot 3.4",
    url: "https://spring.io/blog/3-4",
    domain: "spring.io",
    snippet: "Virtual threads",
    faviconUrl: null,
    publishedAt: null,
  },
  {
    index: 2,
    title: "Docs",
    url: "https://docs.spring.io",
    domain: "docs.spring.io",
    snippet: "Reference",
    faviconUrl: null,
    publishedAt: null,
  },
];

const citations: Citation[] = [
  { marker: 1, sourceIndex: 1, title: "Spring Boot 3.4", url: "https://spring.io/blog/3-4", domain: "spring.io" },
  { marker: 2, sourceIndex: 2, title: "Docs", url: "https://docs.spring.io", domain: "docs.spring.io" },
];

describe("splitAnswerByCitations", () => {
  it("splits prose into text and citation segments", () => {
    const segments = splitAnswerByCitations("Virtual threads are stable [1] and documented [2].", citations);
    expect(segments.map((segment) => segment.type)).toEqual([
      "text",
      "citation",
      "text",
      "citation",
      "text",
    ]);
    expect(segments[1].citation?.url).toBe("https://spring.io/blog/3-4");
    expect(segments[3].value).toBe("2");
  });

  it("keeps unknown markers as plain text", () => {
    const segments = splitAnswerByCitations("Unsourced claim [9].", citations);
    expect(segments).toHaveLength(3);
    expect(segments[1]).toEqual({ type: "text", value: "[9]" });
    expect(segments[2]).toEqual({ type: "text", value: "." });
  });

  it("returns a single text segment when there are no markers", () => {
    expect(splitAnswerByCitations("Plain answer.", citations)).toEqual([
      { type: "text", value: "Plain answer." },
    ]);
  });
});

describe("linkifyCitations", () => {
  it("rewrites known markers into in-page anchors", () => {
    expect(linkifyCitations("A [1] and B [2]", sources)).toBe("A [[1]](#source-1) and B [[2]](#source-2)");
  });

  it("leaves markers without a matching source untouched", () => {
    expect(linkifyCitations("A [7]", sources)).toBe("A [7]");
  });
});

describe("sourceForMarker", () => {
  it("finds the source by marker index", () => {
    expect(sourceForMarker(sources, 2)?.domain).toBe("docs.spring.io");
    expect(sourceForMarker(sources, 5)).toBeUndefined();
  });
});
