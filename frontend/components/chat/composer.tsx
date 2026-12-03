"use client";

import { useEffect, useRef } from "react";
import { ArrowUp, FileText, Globe, Loader2, Paperclip, Square, X } from "lucide-react";
import type { UploadedFile } from "@/lib/types";
import { Button } from "@/components/ui/button";
import { Textarea } from "@/components/ui/textarea";
import { Tooltip } from "@/components/ui/tooltip";
import { ModelSelector } from "@/components/chat/model-selector";
import { cn } from "@/lib/utils";

export function Composer({
  value,
  onChange,
  onSubmit,
  onStop,
  streaming,
  modelKey,
  onModelChange,
  placeholder = "Ask anything…",
  disabled,
  hint,
  webSearch,
  onWebSearchChange,
  attachments = [],
  onAttach,
  onRemoveAttachment,
  uploading = false,
}: {
  value: string;
  onChange: (value: string) => void;
  onSubmit: () => void;
  onStop?: () => void;
  streaming?: boolean;
  modelKey: string;
  onModelChange: (modelKey: string) => void;
  placeholder?: string;
  disabled?: boolean;
  hint?: string;
  webSearch?: boolean;
  onWebSearchChange?: (enabled: boolean) => void;
  attachments?: UploadedFile[];
  onAttach?: (file: File) => void;
  onRemoveAttachment?: (id: string) => void;
  uploading?: boolean;
}) {
  const textareaRef = useRef<HTMLTextAreaElement>(null);
  const fileRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    const element = textareaRef.current;
    if (!element) return;
    element.style.height = "auto";
    element.style.height = `${Math.min(element.scrollHeight, 220)}px`;
  }, [value]);

  const submit = () => {
    if (!value.trim() || streaming || disabled) return;
    onSubmit();
  };

  return (
    <div className="w-full">
      <div
        className={cn(
          "rounded-panel border border-hairline bg-surface px-2.5 py-2 transition-colors focus-within:border-soft/60 sm:px-3 sm:py-2.5",
          "shadow-subtle",
        )}
      >
        {attachments.length ? (
          <div className="mb-1.5 flex flex-wrap gap-1.5">
            {attachments.map((file) => (
              <span
                key={file.id}
                className="inline-flex max-w-[220px] items-center gap-1.5 rounded-pill border border-hairline bg-surface-muted px-2 py-1 text-caption text-muted"
              >
                <FileText className="size-3 shrink-0 text-soft" />
                <span className="truncate">{file.filename}</span>
                {onRemoveAttachment ? (
                  <button
                    type="button"
                    aria-label={`Remove ${file.filename}`}
                    onClick={() => onRemoveAttachment(file.id)}
                    className="text-soft transition-colors hover:text-danger"
                  >
                    <X className="size-3" />
                  </button>
                ) : null}
              </span>
            ))}
          </div>
        ) : null}
        <div className="flex items-start gap-2">
          <span aria-hidden className="mt-2 select-none font-mono text-small text-accent">
            ❯
          </span>
          <Textarea
          ref={textareaRef}
          value={value}
          rows={1}
          placeholder={placeholder}
          disabled={disabled}
          onChange={(event) => onChange(event.target.value)}
          onKeyDown={(event) => {
            if (event.key === "Enter" && !event.shiftKey) {
              event.preventDefault();
              submit();
            }
          }}
          aria-label="Message"
          className="max-h-[220px] min-h-9 px-0 py-1.5 font-mono text-[13px] leading-relaxed"
        />
        </div>
        {streaming ? (
          <p className="mt-1 flex items-center gap-1.5 font-mono text-caption text-soft">
            <span className="inline-block size-1.5 animate-pulse rounded-full bg-accent" />
            working…
          </p>
        ) : null}
        <div className="mt-1.5 flex items-center justify-between gap-2">
          <div className="flex items-center gap-1">
            <input
              ref={fileRef}
              type="file"
              className="hidden"
              onChange={(event) => {
                const file = event.target.files?.[0];
                if (file && onAttach) onAttach(file);
                event.target.value = "";
              }}
            />
            <Tooltip label={onAttach ? "Attach a file (10 MB)" : "Attach a file"}>
              <Button
                variant="quiet"
                size="icon"
                onClick={() => fileRef.current?.click()}
                disabled={!onAttach || uploading}
                aria-label="Attach a file"
              >
                {uploading ? <Loader2 className="size-4 animate-spin" /> : <Paperclip className="size-4" />}
              </Button>
            </Tooltip>
            {onWebSearchChange ? (
              <Tooltip label={webSearch ? "Web grounding on" : "Ground answers in live web results"}>
                <button
                  type="button"
                  onClick={() => onWebSearchChange(!webSearch)}
                  aria-pressed={Boolean(webSearch)}
                  className={cn(
                    "inline-flex h-7 items-center gap-1.5 rounded-pill border px-2.5 text-caption transition-colors",
                    webSearch
                      ? "border-transparent bg-accent-muted text-accent"
                      : "border-hairline text-soft hover:text-ink",
                  )}
                >
                  <Globe className="size-3.5" strokeWidth={1.8} />
                  Web
                </button>
              </Tooltip>
            ) : null}
            <ModelSelector value={modelKey} onChange={onModelChange} compact />
          </div>

          {streaming ? (
            <Button variant="secondary" size="sm" onClick={onStop} className="gap-1.5">
              <Square className="size-3" /> Stop
            </Button>
          ) : (
            <Button
              variant="primary"
              size="icon"
              onClick={submit}
              disabled={!value.trim() || disabled}
              aria-label="Send message"
            >
              <ArrowUp className="size-4" />
            </Button>
          )}
        </div>
      </div>
      <p className="mt-2 text-center text-caption text-soft">
        {hint ?? "Enter to send · Shift + Enter for a new line"}
      </p>
    </div>
  );
}
