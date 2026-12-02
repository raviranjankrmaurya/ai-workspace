"use client";

import { useState } from "react";
import { useQueryClient } from "@tanstack/react-query";
import { Check, ChevronDown, RefreshCw, Sparkles } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { useModels, useProviders } from "@/lib/hooks/use-models";
import { modelsApi } from "@/lib/api/endpoints";
import { ApiError } from "@/lib/api/client";
import { cn } from "@/lib/utils";

const ENV_HINTS: Record<string, string> = {
  openai: "OPENAI_API_KEY",
  anthropic: "ANTHROPIC_API_KEY",
  google: "GOOGLE_AI_API_KEY",
  deepseek: "DEEPSEEK_API_KEY",
  xai: "XAI_API_KEY",
  mistral: "MISTRAL_API_KEY",
  groq: "GROQ_API_KEY",
};

export function ModelSelector({
  value,
  onChange,
  compact = false,
}: {
  value: string;
  onChange: (modelKey: string) => void;
  compact?: boolean;
}) {
  const queryClient = useQueryClient();
  const { data: models = [], isLoading, error } = useModels();
  const providers = useProviders();
  const [refreshing, setRefreshing] = useState(false);
  const selected = models.find((model) => model.modelKey === value);
  const label = value === "auto" ? "Auto" : selected?.displayName ?? "Select model";

  const missingKeys = (providers.data ?? [])
    .filter((provider) => !provider.configured)
    .map((provider) => ENV_HINTS[provider.key] ?? provider.key.toUpperCase());

  const refresh = async () => {
    setRefreshing(true);
    try {
      await modelsApi.refresh();
      await queryClient.invalidateQueries({ queryKey: ["models"] });
      await queryClient.invalidateQueries({ queryKey: ["providers"] });
    } finally {
      setRefreshing(false);
    }
  };

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <Button
          variant="ghost"
          size={compact ? "sm" : "md"}
          className="gap-1.5 text-small text-muted"
          aria-label="Select AI model"
        >
          <Sparkles className="size-3.5 text-soft" strokeWidth={1.7} />
          <span className="max-w-40 truncate">{label}</span>
          <ChevronDown className="size-3.5 text-soft" />
        </Button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="start" className="w-80">
        <DropdownMenuLabel>Routing</DropdownMenuLabel>
        <DropdownMenuItem onSelect={() => onChange("auto")}>
          <Sparkles className="size-3.5" />
          <span className="flex-1">Auto (recommended)</span>
          {value === "auto" ? <Check className="size-3.5 text-accent" /> : null}
        </DropdownMenuItem>
        <DropdownMenuSeparator />
        <DropdownMenuLabel>Models</DropdownMenuLabel>

        {isLoading ? (
          <p className="px-2.5 py-2 text-caption text-soft">Loading models…</p>
        ) : error ? (
          <div className="px-2.5 py-2 text-caption text-danger">
            <p>{error instanceof ApiError ? error.message : "Could not load models."}</p>
            <button
              type="button"
              onClick={() => void refresh()}
              className="mt-1.5 inline-flex items-center gap-1 text-accent hover:underline"
            >
              <RefreshCw className="size-3" /> Retry
            </button>
          </div>
        ) : models.length === 0 ? (
          <div className="px-2.5 py-2 text-caption text-soft">
            <p className="text-ink">No models available yet.</p>
            <p className="mt-1">
              Add a provider key to <code>.env</code>, then restart the backend and refresh:
            </p>
            <p className="mt-1 font-mono text-[11px] text-soft">
              {(missingKeys.length ? missingKeys.slice(0, 3) : ["OPENAI_API_KEY"]).join(" / ")}
            </p>
          </div>
        ) : (
          models.map((model) => (
            <DropdownMenuItem
              key={model.modelKey}
              onSelect={() => model.available && onChange(model.modelKey)}
              className={cn(!model.available && "opacity-55")}
            >
              <span className="flex min-w-0 flex-1 flex-col">
                <span className="truncate text-small">{model.displayName}</span>
                <span className="truncate text-caption text-soft">
                  {model.provider} · {model.tier.toLowerCase()}
                  {model.available ? "" : " · needs API key"}
                </span>
              </span>
              {value === model.modelKey ? <Check className="size-3.5 text-accent" /> : null}
            </DropdownMenuItem>
          ))
        )}

        <DropdownMenuSeparator />
        <button
          type="button"
          onClick={() => void refresh()}
          className="flex w-full items-center gap-2 px-2.5 py-2 text-caption text-muted hover:text-ink"
        >
          <RefreshCw className={cn("size-3", refreshing && "animate-spin")} />
          Refresh model catalog
        </button>
        <div className="px-2.5 pb-2 text-caption text-soft">
          Availability comes from backend credentials. Unconfigured models are disabled, never faked.
        </div>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
