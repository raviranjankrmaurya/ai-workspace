"use client";

import { useEffect, useMemo, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { CornerDownLeft, Download, FilePlus2 } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { Composer } from "@/components/chat/composer";
import { MessageItem } from "@/components/chat/message-item";
import { ArtifactCard } from "@/components/artifacts/artifact-card";
import { ArtifactViewer } from "@/components/artifacts/artifact-viewer";
import { ErrorState } from "@/components/common/error-state";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { useChat } from "@/lib/hooks/use-chat";
import { artifactsApi, chatApi } from "@/lib/api/endpoints";
import { useAuthStore } from "@/lib/stores/auth-store";
import { ApiError } from "@/lib/api/client";
import type { Artifact, Citation, ConversationSummary, Message } from "@/lib/types";

const SUGGESTIONS = [
  "Explain Spring Boot's request lifecycle",
  "Write a PostgreSQL index for a slow query",
  "Summarise the trade-offs of SSE vs WebSockets",
  "Draft a 6-week plan to learn Rust",
];

const EXPORT_FORMATS = [
  { format: "pdf", label: "PDF document" },
  { format: "docx", label: "Word document" },
  { format: "pptx", label: "PowerPoint deck" },
  { format: "html", label: "HTML page" },
] as const;

export function ChatView({
  conversation,
  initialMessages,
  initialCitations = [],
  initialPrompt,
}: {
  conversation: ConversationSummary;
  initialMessages: Message[];
  initialCitations?: Citation[];
  initialPrompt?: string;
}) {
  const router = useRouter();
  const user = useAuthStore((state) => state.user);
  const { messages, modelKey, setModelKey, streaming, error, send, regenerate, continueFrom, stop, sources } =
    useChat({
      conversationId: conversation.id,
      initialMessages,
      initialModelKey: conversation.modelKey ?? user?.defaultModelKey ?? "auto",
    });
  const [draft, setDraft] = useState("");
  const [webSearch, setWebSearch] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [viewing, setViewing] = useState<Artifact | null>(null);
  const [exportError, setExportError] = useState<unknown>(null);
  const bottomRef = useRef<HTMLDivElement>(null);
  const autoSent = useRef(false);

  const artifactsQuery = useQuery({
    queryKey: ["artifacts", conversation.id],
    queryFn: () => artifactsApi.list(conversation.id),
  });

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: streaming ? "auto" : "smooth", block: "end" });
  }, [messages, streaming]);

  useEffect(() => {
    if (autoSent.current || !initialPrompt?.trim() || initialMessages.length > 0) return;
    autoSent.current = true;
    void send(initialPrompt.trim(), webSearch);
    router.replace(`/chat/${conversation.id}`);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const isEmpty = messages.length === 0;
  const subtitle = streaming ? "Generating response…" : `${messages.length} messages`;
  const artifacts = artifactsQuery.data ?? [];
  const lastAssistantId = [...messages].reverse().find((message) => message.role === "ASSISTANT")?.id;
  // Live sources apply to the newest answer; older answers use their stored citations.
  const citationsFor = (message: Message) =>
    message.id === lastAssistantId && sources.length > 0
      ? undefined
      : initialCitations
          .filter((citation) => citation.messageId === message.id)
          .map((citation) => ({
            index: citation.sourceIndex,
            title: citation.title,
            url: citation.url,
            domain: citation.domain,
            snippet: "",
            faviconUrl: null,
            publishedAt: null,
          }));

  const submit = async () => {
    const content = draft.trim();
    if (!content) return;
    setDraft("");
    await send(content, webSearch);
  };

  const editAndResend = async (messageId: string, content: string) => {
    try {
      await chatApi.editMessage(messageId, content);
      await continueFrom(messageId);
    } catch (caught) {
      if (caught instanceof ApiError) {
        console.warn(caught.message);
      }
    }
  };

  const exportAs = async (format: (typeof EXPORT_FORMATS)[number]["format"]) => {
    setExporting(true);
    setExportError(null);
    try {
      const artifact = await chatApi.exportConversation(conversation.id, format);
      await artifactsQuery.refetch();
      setViewing(artifact);
    } catch (caught) {
      setExportError(caught);
    } finally {
      setExporting(false);
    }
  };

  return (
    <>
      <PageHeader
        title={conversation.title}
        subtitle={subtitle}
        actions={
          <div className="flex items-center gap-1.5">
            <Badge tone={webSearch ? "accent" : "neutral"}>
              {modelKey === "auto" ? "Auto routing" : modelKey}
            </Badge>
            <DropdownMenu>
              <DropdownMenuTrigger asChild>
                <Button variant="ghost" size="sm" disabled={exporting || isEmpty} className="gap-1.5">
                  <Download className="size-3.5" /> Export
                </Button>
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end" className="w-56">
                <DropdownMenuLabel>Open the answer as</DropdownMenuLabel>
                {EXPORT_FORMATS.map((option) => (
                  <DropdownMenuItem key={option.format} onSelect={() => void exportAs(option.format)}>
                    <FilePlus2 className="size-3.5" /> {option.label}
                  </DropdownMenuItem>
                ))}
                <DropdownMenuSeparator />
                <div className="px-2.5 py-1.5 text-caption text-soft">
                  Generated on the server and opened in the viewer.
                </div>
              </DropdownMenuContent>
            </DropdownMenu>
          </div>
        }
      />

      <div className="flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-3xl px-4 py-6 md:px-6">
          {artifacts.length > 0 ? (
            <section className="mb-6">
              <h2 className="text-caption font-medium uppercase tracking-[0.08em] text-soft">
                Files in this chat
              </h2>
              <div className="mt-2 space-y-1.5">
                {artifacts.map((artifact) => (
                  <ArtifactCard key={artifact.id} artifact={artifact} onOpen={setViewing} />
                ))}
              </div>
            </section>
          ) : null}

          {exportError ? (
            <div className="mb-5">
              <ErrorState error={exportError} title="Could not create the document" />
            </div>
          ) : null}

          {isEmpty ? (
            <div className="py-10">
              <p className="text-caption uppercase tracking-[0.08em] text-soft">Ratvic chat</p>
              <h2 className="mt-2 text-headline font-medium tracking-tight text-ink">
                What should we work on?
              </h2>
              <p className="mt-2 max-w-lg text-small text-muted">
                Pick a model or let Ratvic route automatically. Switch <strong>Web</strong> on to ground the
                answer in live sources, then export the result as a PDF, Word or PowerPoint file.
              </p>
              <div className="mt-6 grid gap-2 sm:grid-cols-2">
                {SUGGESTIONS.map((suggestion) => (
                  <button
                    key={suggestion}
                    type="button"
                    onClick={() => setDraft(suggestion)}
                    className="flex items-start gap-2 rounded-card border border-hairline bg-surface px-3.5 py-3 text-left text-small text-muted transition-colors hover:border-soft/50 hover:text-ink"
                  >
                    <CornerDownLeft className="mt-0.5 size-3.5 shrink-0 text-soft" />
                    {suggestion}
                  </button>
                ))}
              </div>
            </div>
          ) : (
            <div className="space-y-6">
              {messages.map((message) => (
                <MessageItem
                  key={message.id}
                  message={message}
                  isStreaming={streaming}
                  onRegenerate={message.role === "ASSISTANT" ? regenerate : undefined}
                  onEdit={message.role === "USER" ? editAndResend : undefined}
                  sources={
                    message.role === "ASSISTANT"
                      ? message.id === lastAssistantId && sources.length > 0
                        ? sources
                        : citationsFor(message)
                      : undefined
                  }
                />
              ))}
            </div>
          )}

          {error ? (
            <div className="mt-5">
              <ErrorState error={error} />
            </div>
          ) : null}
          <div ref={bottomRef} className="h-2" />
        </div>
      </div>

      <div className="shrink-0 border-t border-hairline bg-canvas px-4 py-3 md:px-6">
        <div className="mx-auto w-full max-w-3xl">
          <Composer
            value={draft}
            onChange={setDraft}
            onSubmit={() => void submit()}
            onStop={stop}
            streaming={streaming}
            modelKey={modelKey}
            onModelChange={setModelKey}
            webSearch={webSearch}
            onWebSearchChange={setWebSearch}
            hint={
              webSearch
                ? "Web grounding on · answers cite the retrieved pages"
                : "Enter to send · Shift + Enter for a new line"
            }
          />
        </div>
      </div>

      <ArtifactViewer artifact={viewing} onClose={() => setViewing(null)} />
    </>
  );
}
