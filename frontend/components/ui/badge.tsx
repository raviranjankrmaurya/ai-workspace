import * as React from "react";
import { cn } from "@/lib/utils";

export function Badge({
  className,
  tone = "neutral",
  ...props
}: React.HTMLAttributes<HTMLSpanElement> & { tone?: "neutral" | "accent" | "success" | "danger" }) {
  const tones = {
    neutral: "border-hairline bg-surface-muted text-muted",
    accent: "border-transparent bg-accent-muted text-accent",
    success: "border-transparent bg-success/10 text-success",
    danger: "border-transparent bg-danger/10 text-danger",
  } as const;
  return (
    <span
      className={cn(
        "inline-flex items-center gap-1 rounded-pill border px-2 py-0.5 text-caption font-medium",
        tones[tone],
        className,
      )}
      {...props}
    />
  );
}
