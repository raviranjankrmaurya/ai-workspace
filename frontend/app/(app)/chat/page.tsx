"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { ArrowUp, MessageSquare } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { Composer } from "@/components/chat/composer";
import { ErrorState } from "@/components/common/error-state";
import { useAuthStore } from "@/lib/stores/auth-store";
import { chatApi } from "@/lib/api/endpoints";

export default function NewChatPage() {
  const router = useRouter();
  const user = useAuthStore((state) => state.user);
  const [draft, setDraft] = useState("");
  const [modelKey, setModelKey] = useState(user?.defaultModelKey ?? "auto");
  const [creating, setCreating] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const start = async () => {
    const content = draft.trim();
    if (!content || creating) return;
    setCreating(true);
    setError(null);
    try {
      const conversation = await chatApi.createConversation({
        title: content.length > 60 ? `${content.slice(0, 57)}...` : content,
        modelKey: modelKey === "auto" ? undefined : modelKey,
      });
      router.push(`/chat/${conversation.id}?prompt=${encodeURIComponent(content)}`);
    } catch (caught) {
      setError(caught);
      setCreating(false);
    }
  };

  return (
    <>
      <PageHeader title="New chat" subtitle="Start a conversation" />
      <div className="flex flex-1 flex-col items-center justify-center px-4 pb-16">
        <div className="w-full max-w-2xl">
          <div className="mb-6 flex items-center gap-2.5">
            <span className="flex size-9 items-center justify-center rounded-card border border-hairline bg-surface">
              <MessageSquare className="size-4 text-muted" strokeWidth={1.7} />
            </span>
            <div>
              <h2 className="text-title font-medium text-ink">What should we work on?</h2>
              <p className="text-caption text-soft">
                Choose a model, or let Ratvic route automatically.
              </p>
            </div>
          </div>
          {error ? (
            <div className="mb-4">
              <ErrorState error={error} title="Could not start the chat" />
            </div>
          ) : null}
          <Composer
            value={draft}
            onChange={setDraft}
            onSubmit={() => void start()}
            modelKey={modelKey}
            onModelChange={setModelKey}
            disabled={creating}
            placeholder="Ask anything, paste code, or describe a task…"
            hint={creating ? "Creating conversation…" : undefined}
          />
        </div>
      </div>
    </>
  );
}
