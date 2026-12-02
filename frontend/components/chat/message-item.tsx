"use client";

import { useState } from "react";
import { Check, Copy, Pencil, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Badge } from "@/components/ui/badge";
import { Tooltip } from "@/components/ui/tooltip";
import { Markdown } from "@/components/chat/markdown";
import { cn } from "@/lib/utils";
import type { ChatMessageView } from "@/lib/hooks/use-chat";
import type { Source } from "@/lib/types";

export function MessageItem({
  message,
  isStreaming,
  onRegenerate,
  onEdit,
  sources,
}: {
  message: ChatMessageView;
  isStreaming: boolean;
  onRegenerate?: (messageId: string) => void;
  onEdit?: (messageId: string, content: string) => void;
  sources?: Source[];
}) {
  const [copied, setCopied] = useState(false);
  const [editing, setEditing] = useState(false);
  const [draft, setDraft] = useState(message.content);

  const copy = async () => {
    try {
      await navigator.clipboard.writeText(message.content);
      setCopied(true);
      setTimeout(() => setCopied(false), 1600);
    } catch {
      setCopied(false);
    }
  };

  if (message.role === "USER") {
    return (
      <div className="group flex flex-col items-end gap-1.5">
        {editing ? (
          <div className="w-full max-w-[85%] rounded-panel border border-hairline bg-surface p-3">
            <textarea
              value={draft}
              onChange={(event) => setDraft(event.target.value)}
              rows={Math.min(8, Math.max(2, draft.split("\n").length))}
              className="w-full resize-none bg-transparent text-body text-ink focus:outline-none"
              aria-label="Edit message"
            />
            <div className="mt-2 flex justify-end gap-2">
              <Button
                variant="ghost"
                size="sm"
                onClick={() => {
                  setEditing(false);
                  setDraft(message.content);
                }}
              >
                Cancel
              </Button>
              <Button
                variant="primary"
                size="sm"
                onClick={() => {
                  setEditing(false);
                  if (draft.trim() && draft !== message.content) onEdit?.(message.id, draft.trim());
                }}
              >
                Save & resend
              </Button>
            </div>
          </div>
        ) : (
          <>
            <div className="max-w-[85%] whitespace-pre-wrap rounded-panel rounded-tr-md border border-hairline bg-surface-muted px-4 py-2.5 text-body text-ink">
              {message.content}
            </div>
            <div className="flex items-center gap-0.5 opacity-0 transition-opacity group-hover:opacity-100">
              <Tooltip label="Copy">
                <Button variant="quiet" size="icon-sm" onClick={() => void copy()} aria-label="Copy message">
                  {copied ? <Check className="size-3.5" /> : <Copy className="size-3.5" />}
                </Button>
              </Tooltip>
              <Tooltip label="Edit and resend">
                <Button
                  variant="quiet"
                  size="icon-sm"
                  onClick={() => setEditing(true)}
                  aria-label="Edit message"
                >
                  <Pencil className="size-3.5" />
                </Button>
              </Tooltip>
            </div>
          </>
        )}
      </div>
    );
  }

  return (
    <div className="group flex flex-col gap-2">
      <div className="flex items-center gap-2">
        <span className="flex size-5 items-center justify-center rounded-[6px] bg-ink">
          <span className="size-1.5 rounded-[1px] bg-canvas" />
        </span>
        <span className="text-caption text-soft">{message.modelKey ?? "assistant"}</span>
        {message.status === "FAILED" ? (
          <Badge tone="danger">failed</Badge>
        ) : isStreaming && message.status === "STREAMING" ? (
          <span className="text-caption text-soft">streaming…</span>
        ) : null}
      </div>

      <div className={cn("min-w-0", !message.content && isStreaming && "text-soft")}>
        {message.content ? (
          <Markdown content={message.content} />
        ) : isStreaming ? (
          <span className="inline-flex items-center gap-1 text-small text-soft">
            Thinking
            <span className="inline-block h-3 w-[2px] animate-caret bg-soft" />
          </span>
        ) : (
          <p className="text-small text-soft">No content was returned.</p>
        )}
      </div>

      {sources && sources.length > 0 ? (
        <div className="flex flex-wrap gap-1.5">
          {sources.map((source) => (
            <a
              key={source.index}
              href={source.url}
              target="_blank"
              rel="noopener noreferrer"
              title={source.title}
              className="inline-flex max-w-[15rem] items-center gap-1.5 rounded-pill border border-hairline bg-surface px-2 py-1 text-caption text-muted transition-colors hover:border-soft/50 hover:text-ink"
            >
              <span className="flex size-4 shrink-0 items-center justify-center rounded-[4px] bg-surface-muted text-[10px] text-soft">
                {source.index}
              </span>
              <span className="truncate">{source.domain || source.title}</span>
            </a>
          ))}
        </div>
      ) : null}

      {message.errorMessage ? (
        <p className="text-caption text-danger">{message.errorMessage}</p>
      ) : null}

      <div className="flex items-center gap-0.5 opacity-0 transition-opacity group-hover:opacity-100">
        <Tooltip label="Copy">
          <Button variant="quiet" size="icon-sm" onClick={() => void copy()} aria-label="Copy response">
            {copied ? <Check className="size-3.5" /> : <Copy className="size-3.5" />}
          </Button>
        </Tooltip>
        {onRegenerate ? (
          <Tooltip label="Regenerate">
            <Button
              variant="quiet"
              size="icon-sm"
              disabled={isStreaming}
              onClick={() => onRegenerate(message.id)}
              aria-label="Regenerate response"
            >
              <RefreshCw className="size-3.5" />
            </Button>
          </Tooltip>
        ) : null}
      </div>
    </div>
  );
}
