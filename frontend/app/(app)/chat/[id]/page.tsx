"use client";

import { Suspense } from "react";
import { useParams, useSearchParams } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { MessageSquareOff } from "lucide-react";
import { ChatView } from "@/components/chat/chat-view";
import { PageHeader } from "@/components/layout/page-header";
import { EmptyState } from "@/components/common/empty-state";
import { ErrorState } from "@/components/common/error-state";
import { Skeleton } from "@/components/ui/skeleton";
import { chatApi } from "@/lib/api/endpoints";

function ChatConversationPageInner() {
  const params = useParams<{ id: string }>();
  const searchParams = useSearchParams();
  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ["conversation", params.id],
    queryFn: () => chatApi.getConversation(params.id),
    enabled: Boolean(params.id),
    staleTime: 0,
  });

  if (isLoading) {
    return (
      <>
        <PageHeader title="Loading chat" />
        <div className="mx-auto w-full max-w-3xl space-y-3 px-6 py-8">
          <Skeleton className="h-5 w-40" />
          <Skeleton className="h-16 w-full" />
          <Skeleton className="h-24 w-full" />
        </div>
      </>
    );
  }

  if (error || !data) {
    return (
      <>
        <PageHeader title="Chat" />
        <div className="mx-auto w-full max-w-3xl px-6 py-8">
          {error ? (
            <ErrorState error={error} onRetry={() => void refetch()} title="Could not load this chat" />
          ) : (
            <EmptyState
              icon={MessageSquareOff}
              title="Chat not found"
              description="This conversation may have been deleted, or it belongs to another account."
            />
          )}
        </div>
      </>
    );
  }

  return (
    <ChatView
      key={data.conversation.id}
      conversation={data.conversation}
      initialMessages={data.messages}
      initialCitations={data.citations ?? []}
      initialPrompt={searchParams.get("prompt") ?? undefined}
    />
  );
}

export default function ChatConversationPage() {
  return (
    <Suspense
      fallback={
        <>
          <PageHeader title="Loading chat" />
          <div className="mx-auto w-full max-w-3xl space-y-3 px-6 py-8">
            <Skeleton className="h-5 w-40" />
            <Skeleton className="h-16 w-full" />
          </div>
        </>
      }
    >
      <ChatConversationPageInner />
    </Suspense>
  );
}
