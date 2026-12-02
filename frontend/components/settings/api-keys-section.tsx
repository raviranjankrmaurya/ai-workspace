"use client";

import { useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, KeyRound, Loader2, Trash2 } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api/client";
import { keysApi, modelsApi } from "@/lib/api/endpoints";
import type { ProviderInfo } from "@/lib/types";

const LABELS: Record<string, { name: string; placeholder: string; env: string }> = {
  openai: { name: "OpenAI", placeholder: "sk-...", env: "OPENAI_API_KEY" },
  anthropic: { name: "Anthropic", placeholder: "sk-ant-...", env: "ANTHROPIC_API_KEY" },
  google: { name: "Google Gemini", placeholder: "AIza...", env: "GOOGLE_AI_API_KEY" },
  deepseek: { name: "DeepSeek", placeholder: "sk-...", env: "DEEPSEEK_API_KEY" },
  xai: { name: "xAI Grok", placeholder: "xai-...", env: "XAI_API_KEY" },
  mistral: { name: "Mistral", placeholder: "...", env: "MISTRAL_API_KEY" },
  groq: { name: "Groq", placeholder: "gsk_...", env: "GROQ_API_KEY" },
};

export function ApiKeysSection({ providers }: { providers: ProviderInfo[] }) {
  const queryClient = useQueryClient();
  const keys = useQuery({ queryKey: ["user-keys"], queryFn: keysApi.list });
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState<string | null>(null);
  const [message, setMessage] = useState<{ kind: "ok" | "error"; text: string } | null>(null);
  const [custom, setCustom] = useState({ name: "", baseUrl: "", model: "", apiKey: "" });

  const stored = new Map((keys.data ?? []).map((key) => [key.provider, key]));
  const builtIn = providers.length
    ? providers
    : Object.keys(LABELS).map((key) => ({ key, displayName: LABELS[key].name, configured: false }));
  // User-defined OpenAI-compatible endpoints are not in the server catalog; they live in the key list.
  const customRows = (keys.data ?? [])
    .filter((key) => key.custom)
    .map((key) => ({ key: key.provider, displayName: key.provider, configured: false }));
  const rows = [...builtIn, ...customRows];

  const save = async (provider: string) => {
    const value = (drafts[provider] ?? "").trim();
    if (!value) return;
    setBusy(provider);
    setMessage(null);
    try {
      await keysApi.save(provider, value);
      setDrafts((current) => ({ ...current, [provider]: "" }));
      await queryClient.invalidateQueries({ queryKey: ["user-keys"] });
      await queryClient.invalidateQueries({ queryKey: ["models"] });
      setMessage({ kind: "ok", text: `${LABELS[provider]?.name ?? provider} key saved. Models from this provider are now enabled for your account.` });
    } catch (error) {
      setMessage({
        kind: "error",
        text: error instanceof ApiError ? error.message : "Could not save that key.",
      });
    } finally {
      setBusy(null);
    }
  };

  const saveCustom = async () => {
    const name = custom.name.trim().toLowerCase().replace(/[^a-z0-9._-]/g, "-");
    if (!name || !custom.baseUrl.trim() || !custom.model.trim() || !custom.apiKey.trim()) {
      setMessage({ kind: "error", text: "Name, base URL, model id aur API key — chaaron chahiye." });
      return;
    }
    setBusy("__custom__");
    setMessage(null);
    try {
      await keysApi.save(name, custom.apiKey.trim(), custom.baseUrl.trim(), custom.model.trim());
      setCustom({ name: "", baseUrl: "", model: "", apiKey: "" });
      await queryClient.invalidateQueries({ queryKey: ["user-keys"] });
      await queryClient.invalidateQueries({ queryKey: ["models"] });
      setMessage({
        kind: "ok",
        text: `${name} added. Model picker me "custom:${name}" ab available hai.`,
      });
    } catch (error) {
      setMessage({
        kind: "error",
        text: error instanceof ApiError ? error.message : "Could not save that provider.",
      });
    } finally {
      setBusy(null);
    }
  };

  const remove = async (provider: string) => {
    setBusy(provider);
    setMessage(null);
    try {
      await keysApi.remove(provider);
      await queryClient.invalidateQueries({ queryKey: ["user-keys"] });
      await queryClient.invalidateQueries({ queryKey: ["models"] });
      setMessage({ kind: "ok", text: "Key removed." });
    } catch (error) {
      setMessage({
        kind: "error",
        text: error instanceof ApiError ? error.message : "Could not remove that key.",
      });
    } finally {
      setBusy(null);
    }
  };

  return (
    <section className="hairline-card p-4">
      <div className="flex items-start gap-2.5">
        <KeyRound className="mt-0.5 size-4 shrink-0 text-soft" strokeWidth={1.7} />
        <div>
          <h2 className="text-small font-medium text-ink">Your API keys</h2>
          <p className="mt-0.5 text-caption text-muted">
            Bring your own key and this account runs on it. Keys are encrypted before they are stored, only the
            last four characters are shown back, and they are never sent to the browser again.
          </p>
        </div>
      </div>

      <div className="mt-3 space-y-2">
        {rows.map((provider) => {
          const label = LABELS[provider.key] ?? { name: provider.displayName, placeholder: "...", env: provider.key.toUpperCase() };
          const own = stored.get(provider.key);
          return (
            <div key={provider.key} className="rounded-card border border-hairline px-3 py-2.5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <span className="text-small text-ink">{label.name}</span>
                  {own ? <Badge tone="accent">your key {own.hint}</Badge> : null}
                  {provider.configured ? <Badge tone="success">server key</Badge> : null}
                  {!own && !provider.configured ? <Badge>not configured</Badge> : null}
                </div>
                {own ? (
                  <Button
                    variant="ghost"
                    size="sm"
                    className="text-danger"
                    onClick={() => void remove(provider.key)}
                    disabled={busy === provider.key}
                  >
                    {busy === provider.key ? <Loader2 className="size-3.5 animate-spin" /> : <Trash2 className="size-3.5" />}
                    Remove
                  </Button>
                ) : null}
              </div>
              <div className="mt-2 flex gap-2">
                <Input
                  type="password"
                  autoComplete="off"
                  value={drafts[provider.key] ?? ""}
                  onChange={(event) =>
                    setDrafts((current) => ({ ...current, [provider.key]: event.target.value }))
                  }
                  placeholder={own ? "Replace with a new key" : label.placeholder}
                  aria-label={`${label.name} API key`}
                  className="h-9 flex-1"
                />
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => void save(provider.key)}
                  disabled={busy === provider.key || !(drafts[provider.key] ?? "").trim()}
                >
                  {busy === provider.key ? <Loader2 className="size-3.5 animate-spin" /> : <Check className="size-3.5" />}
                  Save
                </Button>
              </div>
              {own?.custom ? (
                <p className="mt-1.5 text-caption text-soft">
                  <code>{own.baseUrl}</code> · model <code>{own.model}</code>
                </p>
              ) : (
                <p className="mt-1.5 text-caption text-soft">
                  Server fallback: <code>{label.env}</code>
                </p>
              )}
            </div>
          );
        })}
      </div>

      <div className="mt-3 rounded-card border border-hairline px-3 py-3">
        <p className="text-small text-ink">Koi bhi OpenAI-compatible API add karein</p>
        <p className="mt-0.5 text-caption text-muted">
          OpenRouter, Together, Fireworks, vLLM, Ollama — jo bhi <code>/chat/completions</code> deta ho. Key sirf
          aapke account ke liye use hoti hai.
        </p>
        <div className="mt-2 grid gap-2 sm:grid-cols-2">
          <Input
            value={custom.name}
            onChange={(event) => setCustom((current) => ({ ...current, name: event.target.value }))}
            placeholder="name (openrouter)"
            aria-label="Custom provider name"
            className="h-9"
          />
          <Input
            value={custom.baseUrl}
            onChange={(event) => setCustom((current) => ({ ...current, baseUrl: event.target.value }))}
            placeholder="https://openrouter.ai/api/v1"
            aria-label="Custom provider base URL"
            className="h-9"
          />
          <Input
            value={custom.model}
            onChange={(event) => setCustom((current) => ({ ...current, model: event.target.value }))}
            placeholder="meta-llama/llama-3.1-70b-instruct"
            aria-label="Custom provider model id"
            className="h-9"
          />
          <Input
            type="password"
            autoComplete="off"
            value={custom.apiKey}
            onChange={(event) => setCustom((current) => ({ ...current, apiKey: event.target.value }))}
            placeholder="sk-..."
            aria-label="Custom provider API key"
            className="h-9"
          />
        </div>
        <Button
          variant="secondary"
          size="sm"
          className="mt-2"
          onClick={() => void saveCustom()}
          disabled={busy === "__custom__"}
        >
          {busy === "__custom__" ? <Loader2 className="size-3.5 animate-spin" /> : <Check className="size-3.5" />}
          Add provider
        </Button>
      </div>

      {message ? (
        <p className={`mt-3 text-caption ${message.kind === "ok" ? "text-success" : "text-danger"}`}>
          {message.text}
        </p>
      ) : null}
      <p className="mt-2 text-caption text-soft">
        Keys are used only for your own requests. Delete a key any time; the server key (if any) takes over.
      </p>
    </section>
  );
}
