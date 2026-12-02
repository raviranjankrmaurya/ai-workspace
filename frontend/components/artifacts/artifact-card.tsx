"use client";

import { FileText, Maximize2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import type { Artifact } from "@/lib/types";

const KIND_LABEL: Record<string, string> = {
  PDF: "PDF",
  DOCX: "Word",
  PPTX: "Slides",
  HTML: "HTML",
  IMAGE: "Image",
  VIDEO: "Video",
  OTHER: "File",
};

export function ArtifactCard({
  artifact,
  onOpen,
}: {
  artifact: Artifact;
  onOpen: (artifact: Artifact) => void;
}) {
  return (
    <div className="flex items-center gap-2.5 rounded-card border border-hairline bg-surface px-3 py-2.5">
      <span className="flex size-8 shrink-0 items-center justify-center rounded-lg border border-hairline bg-surface-muted">
        <FileText className="size-4 text-muted" strokeWidth={1.7} />
      </span>
      <div className="min-w-0 flex-1">
        <p className="truncate text-small text-ink">{artifact.title}</p>
        <p className="truncate text-caption text-soft">{artifact.fileName}</p>
      </div>
      <Badge>{KIND_LABEL[artifact.kind] ?? artifact.kind}</Badge>
      <Button variant="secondary" size="sm" onClick={() => onOpen(artifact)} className="gap-1.5">
        <Maximize2 className="size-3.5" /> Open
      </Button>
    </div>
  );
}
