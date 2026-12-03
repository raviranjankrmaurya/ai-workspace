"use client";

import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Loader2, MessageSquarePlus, Paperclip, Send, Sparkles } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ErrorState } from "@/components/common/error-state";
import { directApi, filesApi } from "@/lib/api/endpoints";
import { useAuthStore } from "@/lib/stores/auth-store";
import type { DirectThread } from "@/lib/types";
import { cn } from "@/lib/utils";

/** Direct messages between people. Write @ratvic to invite the assistant into the thread. */
export default function ChatsPage() {
  const queryClient = useQueryClient();
  const [selected, setSelected] = useState<DirectThread | null>(null);
  const [username, setUsername] = useState("");
  const [draft, setDraft] = useState("");
  const [sending, setSending] = useState(false);
  const me = useAuthStore((state) => state.user);
  const ownHandle = username.replace(/^@/, "").trim().toLowerCase();
  const sameAsMe = Boolean(me?.username) && ownHandle === (me?.username ?? "").toLowerCase();

  const threads = useQuery({ queryKey: ["direct-threads"], queryFn: directApi.threads });
  const messages = useQuery({
    queryKey: ["direct-messages", selected?.id],
    queryFn: () => directApi.messages(selected!.id),
    enabled: Boolean(selected),
    refetchInterval: 5000,
  });

  const open = useMutation({
    mutationFn: () => directApi.open(username.trim()),
    onSuccess: async (thread) => {
      setUsername("");
      setSelected(thread);
      await queryClient.invalidateQueries({ queryKey: ["direct-threads"] });
    },
  });

  const send = async (fileId?: string) => {
    if (!selected || (!draft.trim() && !fileId)) return;
    setSending(true);
    try {
      await directApi.send(selected.id, draft.trim(), fileId);
      setDraft("");
      await queryClient.invalidateQueries({ queryKey: ["direct-messages", selected.id] });
      await queryClient.invalidateQueries({ queryKey: ["direct-threads"] });
    } finally {
      setSending(false);
    }
  };

  return (
    <>
      <PageHeader title="Chats" subtitle="Message people by @username" />
      <div className="flex-1 overflow-hidden">
        <div className="mx-auto grid h-full w-full max-w-5xl grid-rows-[auto_1fr] gap-4 px-4 py-6 md:grid-cols-[280px_1fr] md:grid-rows-1 md:px-6">
          <section className="space-y-3">
            <div className="flex gap-2">
              <Input
                value={username}
                onChange={(event) => setUsername(event.target.value)}
                placeholder="@username"
                aria-label="Start a chat with a username"
                className="h-9"
              />
              <Button
                variant="secondary"
                size="icon"
                aria-label="Open chat"
                disabled={!username.trim() || open.isPending}
                onClick={() => open.mutate()}
              >
                {open.isPending ? <Loader2 className="size-4 animate-spin" /> : <MessageSquarePlus className="size-4" />}
              </Button>
            </div>
            {sameAsMe ? (
              <p className="text-caption text-soft">That is your own handle — enter someone else&apos;s @username.</p>
            ) : null}
            {open.isError ? (
              <ErrorState compact error={open.error} title="Could not open that chat" />
            ) : null}

            <ul className="space-y-1">
              {(threads.data ?? []).map((thread) => (
                <li key={thread.id}>
                  <button
                    type="button"
                    onClick={() => setSelected(thread)}
                    className={cn(
                      "w-full rounded-lg px-2.5 py-2 text-left transition-colors",
                      selected?.id === thread.id ? "bg-surface-muted" : "hover:bg-surface-muted",
                    )}
                  >
                    <p className="truncate text-small text-ink">@{thread.peerUsername}</p>
                    <p className="truncate text-caption text-soft">{thread.lastMessage || "No messages yet"}</p>
                  </button>
                </li>
              ))}
              {!threads.isLoading && !(threads.data ?? []).length ? (
                <li className="px-2.5 py-2 text-caption text-soft">
                  No chats yet. Start one with someone&apos;s @username.
                </li>
              ) : null}
            </ul>
          </section>

          <section className="flex min-h-[300px] flex-col rounded-card border border-hairline bg-surface md:min-h-0">
            {selected ? (
              <>
                <header className="flex items-center justify-between border-b border-hairline px-4 py-3">
                  <div>
                    <p className="text-small font-medium text-ink">@{selected.peerUsername}</p>
                    <p className="text-caption text-soft">{selected.peerDisplayName}</p>
                  </div>
                  <span className="inline-flex items-center gap-1.5 rounded-pill border border-hairline px-2 py-1 text-caption text-soft">
                    <Sparkles className="size-3" /> @ratvic to ask the assistant
                  </span>
                </header>

                <div className="flex-1 space-y-3 overflow-y-auto px-4 py-4">
                  {(messages.data ?? []).map((message) => (
                    <div
                      key={message.id}
                      className={cn("flex", message.kind === "AI" ? "justify-start" : "justify-end")}
                    >
                      <div
                        className={cn(
                          "max-w-[80%] rounded-card px-3 py-2 text-small",
                          message.kind === "AI"
                            ? "border border-accent/25 bg-accent/[0.06] text-ink"
                            : "bg-surface-muted text-ink",
                        )}
                      >
                        <p className="mb-0.5 text-caption text-soft">
                          {message.kind === "AI" ? "Ratvic" : `@${message.senderUsername}`}
                        </p>
                        <p className="whitespace-pre-wrap">{message.content}</p>
                      </div>
                    </div>
                  ))}
                  {!(messages.data ?? []).length ? (
                    <p className="text-caption text-soft">
                      Say hello, or write <code>@ratvic</code> to ask the assistant something.
                    </p>
                  ) : null}
                </div>

                <div className="flex items-center gap-2 border-t border-hairline px-3 py-2.5">
                  <label className="cursor-pointer text-soft transition-colors hover:text-ink" aria-label="Attach a file">
                    <Paperclip className="size-4" />
                    <input
                      type="file"
                      className="hidden"
                      onChange={async (event) => {
                        const file = event.target.files?.[0];
                        event.target.value = "";
                        if (!file) return;
                        const uploaded = await filesApi.upload(file);
                        await send(uploaded.id);
                      }}
                    />
                  </label>
                  <Input
                    value={draft}
                    onChange={(event) => setDraft(event.target.value)}
                    onKeyDown={(event) => {
                      if (event.key === "Enter" && !event.shiftKey) {
                        event.preventDefault();
                        void send();
                      }
                    }}
                    placeholder="Message… (mention @ratvic for an AI answer)"
                    aria-label="Message"
                    className="h-9 border-0 focus-visible:ring-0"
                  />
                  <Button variant="primary" size="icon" onClick={() => void send()} disabled={sending || !draft.trim()}>
                    {sending ? <Loader2 className="size-4 animate-spin" /> : <Send className="size-4" />}
                  </Button>
                </div>
              </>
            ) : (
              <div className="flex flex-1 items-center justify-center p-8 text-center">
                <p className="text-small text-muted">Pick a chat, or start one above.</p>
              </div>
            )}
          </section>
        </div>
      </div>
    </>
  );
}
