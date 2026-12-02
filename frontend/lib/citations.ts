import type { Citation, Source } from "./types";

export interface AnswerSegment {
  type: "text" | "citation";
  value: string;
  citation?: Citation;
}

const MARKER = /\[(\d{1,2})\]/g;

/**
 * Splits an answer into text and citation segments so the UI can render
 * clickable, numbered source chips inline with the prose.
 */
export function splitAnswerByCitations(answer: string, citations: Citation[]): AnswerSegment[] {
  const byMarker = new Map<number, Citation>();
  for (const citation of citations) {
    if (!byMarker.has(citation.marker)) byMarker.set(citation.marker, citation);
  }

  const segments: AnswerSegment[] = [];
  let cursor = 0;
  for (const match of answer.matchAll(MARKER)) {
    const index = match.index ?? 0;
    const marker = Number(match[1]);
    if (index > cursor) {
      segments.push({ type: "text", value: answer.slice(cursor, index) });
    }
    const citation = byMarker.get(marker);
    if (citation) {
      segments.push({ type: "citation", value: String(marker), citation });
    } else {
      segments.push({ type: "text", value: match[0] });
    }
    cursor = index + match[0].length;
  }
  if (cursor < answer.length) {
    segments.push({ type: "text", value: answer.slice(cursor) });
  }
  return segments;
}

export function sourceForMarker(sources: Source[], marker: number): Source | undefined {
  return sources.find((source) => source.index === marker);
}

/**
 * Rewrites inline [n] markers into in-page anchor links so the answer keeps its
 * Markdown structure while every marker stays clickable.
 */
export function linkifyCitations(answer: string, sources: Source[]): string {
  const available = new Set(sources.map((source) => source.index));
  return answer.replace(MARKER, (match, rawIndex: string) => {
    const index = Number(rawIndex);
    return available.has(index) ? `[[${index}]](#source-${index})` : match;
  });
}
