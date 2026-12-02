"use client";

import { useEffect, useRef } from "react";
import { ArrowUp, Globe, Paperclip, Square } from "lucide-react";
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
}) {
  const textareaRef = useRef<HTMLTextAreaElement>(null);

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
          "rounded-panel border border-hairline bg-surface px-3 py-2.5 transition-colors focus-within:border-soft/60",
          "shadow-subtle",
        )}
      >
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
          className="max-h-[220px] min-h-9 px-1 py-1.5"
        />
        <div className="mt-1.5 flex items-center justify-between gap-2">
          <div className="flex items-center gap-1">
            <Tooltip label="Attachments are not implemented yet">
              <Button
                variant="quiet"
                size="icon"
                aria-disabled="true"
                className="cursor-not-allowed opacity-55"
                onClick={(event) => event.preventDefault()}
              >
                <Paperclip className="size-4" />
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
