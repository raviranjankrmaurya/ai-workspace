"use client";

import { useEffect, useState } from "react";
import * as DialogPrimitive from "@radix-ui/react-dialog";
import {
  Download,
  ExternalLink,
  FileText,
  Maximize2,
  Minus,
  Plus,
  RotateCcw,
  X,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Tooltip } from "@/components/ui/tooltip";
import { cn } from "@/lib/utils";
import type { Artifact } from "@/lib/types";

const KIND_LABEL: Record<string, string> = {
  PDF: "PDF",
  DOCX: "Word",
  PPTX: "PowerPoint",
  HTML: "HTML",
  IMAGE: "Image",
  VIDEO: "Video",
  OTHER: "File",
};

function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

/**
 * In-chat document/media viewer. PDF and HTML render in a sandboxed frame, Office documents use the
 * server-rendered HTML preview, images and videos play natively. Zoom is applied to the content
 * wrapper so nothing reflows unexpectedly.
 */
export function ArtifactViewer({
  artifact,
  onClose,
}: {
  artifact: Artifact | null;
  onClose: () => void;
}) {
  const [zoom, setZoom] = useState(1);

  useEffect(() => {
    setZoom(1);
  }, [artifact?.id]);

  if (!artifact) return null;

  const frameSrc =
    artifact.kind === "DOCX" || artifact.kind === "PPTX"
      ? artifact.previewUrl ?? artifact.contentUrl
      : artifact.kind === "HTML"
        ? artifact.previewUrl ?? artifact.contentUrl
        : artifact.contentUrl;

  const clamp = (value: number) => Math.min(2, Math.max(0.5, Number(value.toFixed(2))));

  return (
    <DialogPrimitive.Root open={Boolean(artifact)} onOpenChange={(open) => !open && onClose()}>
      <DialogPrimitive.Portal>
        <DialogPrimitive.Overlay className="fixed inset-0 z-50 bg-ink/40 backdrop-blur-[2px]" />
        <DialogPrimitive.Content
          className="fixed inset-x-2 inset-y-4 z-50 mx-auto flex max-w-6xl flex-col overflow-hidden rounded-panel border border-hairline bg-surface shadow-raised sm:inset-x-6 sm:inset-y-8"
          aria-describedby={undefined}
        >
          <header className="flex shrink-0 flex-wrap items-center gap-2 border-b border-hairline px-3 py-2.5 sm:px-4">
            <span className="flex size-8 items-center justify-center rounded-lg border border-hairline bg-surface-muted">
              <FileText className="size-4 text-muted" strokeWidth={1.7} />
            </span>
            <div className="min-w-0 flex-1">
              <DialogPrimitive.Title className="truncate text-small font-medium text-ink">
                {artifact.title}
              </DialogPrimitive.Title>
              <p className="truncate text-caption text-soft">
                {KIND_LABEL[artifact.kind] ?? artifact.kind} · {formatBytes(artifact.sizeBytes)} ·{" "}
                {artifact.fileName}
              </p>
            </div>
            <Badge>{KIND_LABEL[artifact.kind] ?? artifact.kind}</Badge>

            <div className="flex items-center gap-0.5">
              <Tooltip label="Zoom out">
                <Button variant="quiet" size="icon-sm" aria-label="Zoom out" onClick={() => setZoom((z) => clamp(z - 0.15))}>
                  <Minus className="size-3.5" />
                </Button>
              </Tooltip>
              <span className="w-10 text-center text-caption tabular-nums text-soft">
                {Math.round(zoom * 100)}%
              </span>
              <Tooltip label="Zoom in">
                <Button variant="quiet" size="icon-sm" aria-label="Zoom in" onClick={() => setZoom((z) => clamp(z + 0.15))}>
                  <Plus className="size-3.5" />
                </Button>
              </Tooltip>
              <Tooltip label="Reset zoom">
                <Button variant="quiet" size="icon-sm" aria-label="Reset zoom" onClick={() => setZoom(1)}>
                  <RotateCcw className="size-3.5" />
                </Button>
              </Tooltip>
              <Tooltip label="Fit to width">
                <Button variant="quiet" size="icon-sm" aria-label="Fit to width" onClick={() => setZoom(1)}>
                  <Maximize2 className="size-3.5" />
                </Button>
              </Tooltip>
              <Tooltip label="Open in new tab">
                <Button variant="quiet" size="icon-sm" asChild>
                  <a href={artifact.contentUrl} target="_blank" rel="noopener noreferrer" aria-label="Open in new tab">
                    <ExternalLink className="size-3.5" />
                  </a>
                </Button>
              </Tooltip>
              <Tooltip label="Download">
                <Button variant="quiet" size="icon-sm" asChild>
                  <a href={artifact.contentUrl} download={artifact.fileName} aria-label="Download">
                    <Download className="size-3.5" />
                  </a>
                </Button>
              </Tooltip>
              <DialogPrimitive.Close asChild>
                <Button variant="ghost" size="icon-sm" aria-label="Close viewer">
                  <X className="size-4" />
                </Button>
              </DialogPrimitive.Close>
            </div>
          </header>

          <div className="flex-1 overflow-auto bg-canvas p-2 sm:p-3">
            <div
              className={cn("mx-auto h-full w-full origin-top transition-transform")}
              style={{ transform: `scale(${zoom})`, width: zoom > 1 ? `${100 / zoom}%` : undefined }}
            >
              {artifact.kind === "IMAGE" ? (
                // eslint-disable-next-line @next/next/no-img-element
                <img
                  src={artifact.contentUrl}
                  alt={artifact.title}
                  className="mx-auto max-h-full max-w-full rounded-lg border border-hairline bg-surface object-contain"
                />
              ) : artifact.kind === "VIDEO" ? (
                <video
                  src={artifact.contentUrl}
                  controls
                  className="mx-auto max-h-full w-full rounded-lg border border-hairline bg-black"
                />
              ) : (
                <iframe
                  key={`${artifact.id}-${zoom}`}
                  src={frameSrc}
                  title={artifact.title}
                  sandbox={artifact.kind === "HTML" ? "" : "allow-same-origin allow-scripts allow-popups"}
                  className="h-full min-h-[60vh] w-full rounded-lg border border-hairline bg-surface"
                />
              )}
            </div>
          </div>
        </DialogPrimitive.Content>
      </DialogPrimitive.Portal>
    </DialogPrimitive.Root>
  );
}
