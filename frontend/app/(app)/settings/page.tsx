"use client";

import { useEffect, useState } from "react";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, Loader2, Monitor, Moon, Sun } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { Separator } from "@/components/ui/separator";
import { ErrorState } from "@/components/common/error-state";
import { ApiKeysSection } from "@/components/settings/api-keys-section";
import { authApi, modelsApi, toolsApi, usageApi } from "@/lib/api/endpoints";
import { useAuthStore } from "@/lib/stores/auth-store";
import { useUiStore, type Theme } from "@/lib/stores/ui-store";
import { cn } from "@/lib/utils";

const THEMES: { value: Theme; label: string; icon: typeof Sun }[] = [
  { value: "light", label: "Light", icon: Sun },
  { value: "dark", label: "Dark", icon: Moon },
  { value: "system", label: "System", icon: Monitor },
];

export default function SettingsPage() {
  const queryClient = useQueryClient();
  const user = useAuthStore((state) => state.user);
  const setUser = useAuthStore((state) => state.setUser);
  const theme = useUiStore((state) => state.theme);
  const setTheme = useUiStore((state) => state.setTheme);

  const [displayName, setDisplayName] = useState(user?.displayName ?? "");
  const [username, setUsername] = useState(user?.username ?? "");
  const [profession, setProfession] = useState(user?.profession ?? "");
  const [about, setAbout] = useState(user?.about ?? "");
  const [instructions, setInstructions] = useState(user?.instructions ?? "");
  const [defaultModelKey, setDefaultModelKey] = useState(user?.defaultModelKey ?? "");
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [error, setError] = useState<unknown>(null);

  useEffect(() => {
    setDisplayName(user?.displayName ?? "");
    setDefaultModelKey(user?.defaultModelKey ?? "");
    setUsername(user?.username ?? "");
    setProfession(user?.profession ?? "");
    setAbout(user?.about ?? "");
    setInstructions(user?.instructions ?? "");
  }, [user?.displayName, user?.defaultModelKey, user?.username, user?.profession, user?.about, user?.instructions]);

  const models = useQuery({ queryKey: ["models"], queryFn: modelsApi.list });
  const providers = useQuery({ queryKey: ["providers"], queryFn: modelsApi.providers });
  const usage = useQuery({ queryKey: ["usage"], queryFn: usageApi.summary });
  const tools = useQuery({ queryKey: ["tools"], queryFn: toolsApi.catalog, staleTime: 120_000 });

  const save = async () => {
    setSaving(true);
    setError(null);
    try {
      const updated = await authApi.updateProfile({
        displayName: displayName.trim(),
        defaultModelKey,
        theme,
        username: username.trim(),
        profession: profession.trim(),
        about: about.trim(),
        instructions: instructions.trim(),
      });
      setUser(updated);
      setSaved(true);
      setTimeout(() => setSaved(false), 2000);
      await queryClient.invalidateQueries({ queryKey: ["usage"] });
    } catch (caught) {
      setError(caught);
    } finally {
      setSaving(false);
    }
  };

  return (
    <>
      <PageHeader title="Settings" subtitle="Profile, model routing and workspace configuration" />
      <div className="flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-2xl space-y-8 px-4 py-8 md:px-6">
          <section id="memory" className="space-y-4">
            <div>
              <h2 className="text-title font-medium text-ink">What Ratvic knows about you</h2>
              <p className="mt-1 text-small text-muted">
                Sent to the model with every request so answers fit you. You can change or clear it any time.
              </p>
            </div>
            <div className="hairline-card space-y-4 p-4">
              <div className="space-y-1.5">
                <Label htmlFor="profession">Profession</Label>
                <Input
                  id="profession"
                  value={profession}
                  onChange={(event) => setProfession(event.target.value)}
                  placeholder="Backend engineer, B.Tech student, product designer…"
                  className="max-w-md"
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="about">About you</Label>
                <textarea
                  id="about"
                  value={about}
                  onChange={(event) => setAbout(event.target.value)}
                  rows={3}
                  placeholder="Java + Spring Boot, preparing for interviews, based in Patna."
                  className="w-full resize-y rounded-lg border border-hairline bg-surface px-3 py-2 text-small text-ink outline-none focus:border-accent/50"
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="instructions">Standing instructions</Label>
                <textarea
                  id="instructions"
                  value={instructions}
                  onChange={(event) => setInstructions(event.target.value)}
                  rows={3}
                  placeholder="Answer in Hinglish, keep code examples short, always show the file path."
                  className="w-full resize-y rounded-lg border border-hairline bg-surface px-3 py-2 text-small text-ink outline-none focus:border-accent/50"
                />
                <p className="text-caption text-soft">
                  These apply to every new answer, in search and chat mode both.
                </p>
              </div>
              <Button variant="primary" onClick={() => void save()} disabled={saving}>
                {saving ? <Loader2 className="size-4 animate-spin" /> : null}
                Save memory
              </Button>
            </div>
          </section>

          <section id="account" className="space-y-4">
            <div>
              <h2 className="text-title font-medium text-ink">Account</h2>
              <p className="mt-1 text-small text-muted">How your name appears across the workspace.</p>
            </div>
            {error ? <ErrorState error={error} title="Could not save" /> : null}
            <div className="hairline-card space-y-4 p-4">
              <div className="space-y-1.5">
                <Label htmlFor="displayName">Display name</Label>
                <Input
                  id="displayName"
                  value={displayName}
                  onChange={(event) => setDisplayName(event.target.value)}
                  className="max-w-sm"
                />
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="username">Username</Label>
                <div className="flex items-center gap-2">
                  <span className="text-small text-soft">@</span>
                  <Input
                    id="username"
                    value={username}
                    onChange={(event) => setUsername(event.target.value)}
                    placeholder="raviranjan"
                    className="max-w-sm"
                  />
                </div>
                <p className="text-caption text-soft">
                  Unique handle, 3-30 characters (lowercase letters, digits, underscore). People will reach you
                  as @{username || "yourname"}.
                </p>
              </div>
              <div className="space-y-1.5">
                <Label htmlFor="email">Email</Label>
                <Input id="email" value={user?.email ?? ""} readOnly disabled className="max-w-sm" />
                <p className="text-caption text-soft">Email changes are not implemented yet.</p>
              </div>
              <div className="flex items-center gap-3 pt-1">
                <Button variant="primary" onClick={() => void save()} disabled={saving}>
                  {saving ? <Loader2 className="size-4 animate-spin" /> : null}
                  Save changes
                </Button>
                {saved ? (
                  <span className="inline-flex items-center gap-1 text-caption text-success">
                    <Check className="size-3.5" /> Saved
                  </span>
                ) : null}
              </div>
            </div>
          </section>

          <Separator />

          <ApiKeysSection providers={providers.data ?? []} />

          <Separator />

          <section className="space-y-4">
            <div>
              <h2 className="text-title font-medium text-ink">Model routing</h2>
              <p className="mt-1 text-small text-muted">
                Your default model is used when a request asks for automatic selection.
              </p>
            </div>
            <div className="hairline-card divide-y divide-hairline">
              <label className="flex cursor-pointer items-center gap-3 p-3.5">
                <input
                  type="radio"
                  name="default-model"
                  value=""
                  checked={defaultModelKey === ""}
                  onChange={() => setDefaultModelKey("")}
                  className="size-3.5 accent-[hsl(var(--ink))]"
                />
                <span className="flex-1">
                  <span className="block text-small text-ink">Automatic</span>
                  <span className="block text-caption text-soft">
                    The router picks fast, balanced or powerful based on the prompt.
                  </span>
                </span>
              </label>
              {(models.data ?? []).map((model) => (
                <label
                  key={model.modelKey}
                  className={cn(
                    "flex cursor-pointer items-center gap-3 p-3.5",
                    !model.available && "opacity-55",
                  )}
                >
                  <input
                    type="radio"
                    name="default-model"
                    value={model.modelKey}
                    checked={defaultModelKey === model.modelKey}
                    disabled={!model.available}
                    onChange={() => setDefaultModelKey(model.modelKey)}
                    className="size-3.5 accent-[hsl(var(--ink))]"
                  />
                  <span className="flex-1">
                    <span className="block text-small text-ink">{model.displayName}</span>
                    <span className="block text-caption text-soft">
                      {model.provider} · {model.contextWindow.toLocaleString()} tokens context
                    </span>
                  </span>
                  {model.available ? (
                    <Badge tone="success">ready</Badge>
                  ) : (
                    <Badge>needs API key</Badge>
                  )}
                </label>
              ))}
            </div>
          </section>

          <Separator />

          <section className="space-y-4">
            <div>
              <h2 className="text-title font-medium text-ink">Appearance</h2>
              <p className="mt-1 text-small text-muted">Light, dark or follow your operating system.</p>
            </div>
            <div className="flex gap-2">
              {THEMES.map((option) => (
                <button
                  key={option.value}
                  type="button"
                  onClick={() => setTheme(option.value)}
                  className={cn(
                    "flex flex-1 items-center justify-center gap-2 rounded-card border px-3 py-3 text-small transition-colors",
                    theme === option.value
                      ? "border-ink/25 bg-surface-muted text-ink"
                      : "border-hairline bg-surface text-muted hover:text-ink",
                  )}
                >
                  <option.icon className="size-3.5" strokeWidth={1.7} />
                  {option.label}
                </button>
              ))}
            </div>
          </section>

          <Separator />

          <section className="space-y-4">
            <div>
              <h2 className="text-title font-medium text-ink">Usage</h2>
              <p className="mt-1 text-small text-muted">Token totals recorded from provider responses.</p>
            </div>
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
              {[
                { label: "Chats", value: usage.data?.chatConversations ?? 0 },
                { label: "Searches", value: usage.data?.searchConversations ?? 0 },
                { label: "Input tokens", value: usage.data?.inputTokens ?? 0 },
                { label: "Output tokens", value: usage.data?.outputTokens ?? 0 },
              ].map((stat) => (
                <div key={stat.label} className="rounded-card border border-hairline bg-surface p-3">
                  <p className="text-caption text-soft">{stat.label}</p>
                  <p className="mt-1 text-title font-medium tabular-nums text-ink">
                    {stat.value.toLocaleString()}
                  </p>
                </div>
              ))}
            </div>
          </section>

          <Separator />

          <section className="space-y-4">
            <div>
              <h2 className="text-title font-medium text-ink">Tools</h2>
              <p className="mt-1 text-small text-muted">
                Each capability runs on the backend, is rate limited and is recorded for audit.
              </p>
            </div>
            <div className="hairline-card divide-y divide-hairline">
              {(tools.data ?? []).map((tool) => (
                <div key={tool.name} className="flex items-start gap-3 px-3.5 py-2.5">
                  <span className="mt-0.5 w-24 shrink-0 font-mono text-caption text-soft">{tool.name}</span>
                  <span className="min-w-0 flex-1">
                    <span className="block text-small text-ink">{tool.displayName}</span>
                    <span className="block text-caption text-muted">{tool.description}</span>
                  </span>
                  <Badge>{tool.category.toLowerCase()}</Badge>
                </div>
              ))}
              {tools.isLoading ? <p className="px-3.5 py-2.5 text-caption text-soft">Loading tools…</p> : null}
            </div>
          </section>

          <Separator />

          <section className="space-y-4">
            <div>
              <h2 className="text-title font-medium text-ink">Providers</h2>
              <p className="mt-1 text-small text-muted">
                Configured on the backend through environment variables. Keys never reach the browser.
              </p>
            </div>
            <div className="hairline-card divide-y divide-hairline">
              {(providers.data ?? []).map((provider) => (
                <div key={provider.key} className="flex items-center justify-between px-3.5 py-2.5">
                  <span className="text-small text-ink">{provider.displayName}</span>
                  {provider.configured ? (
                    <Badge tone="success">configured</Badge>
                  ) : (
                    <Badge>missing credentials</Badge>
                  )}
                </div>
              ))}
            </div>
            <div className="flex items-center justify-between rounded-card border border-hairline bg-surface px-3.5 py-3">
              <div>
                <p className="text-small text-ink">Stream responses</p>
                <p className="text-caption text-soft">
                  Streaming is always on for chat and search answers.
                </p>
              </div>
              <Switch checked disabled aria-readonly />
            </div>
          </section>
        </div>
      </div>
    </>
  );
}
