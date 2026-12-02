"use client";

import { useParams, useRouter } from "next/navigation";
import { useQuery } from "@tanstack/react-query";
import { Globe, SearchX } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { SearchAnswer } from "@/components/search/search-answer";
import { ErrorState } from "@/components/common/error-state";
import { EmptyState } from "@/components/common/empty-state";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { searchApi } from "@/lib/api/endpoints";
import { formatRelativeTime } from "@/lib/utils";

export default function SavedSearchPage() {
  const params = useParams<{ id: string }>();
  const router = useRouter();
  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ["search-detail", params.id],
    queryFn: () => searchApi.detail(params.id),
    enabled: Boolean(params.id),
  });

  const assistantMessage = data?.messages.find((message) => message.role === "ASSISTANT");

  return (
    <>
      <PageHeader
        title={data?.query ?? "Search"}
        subtitle={data ? `${data.provider} · ${formatRelativeTime(data.conversation.updatedAt)}` : undefined}
      />
      <div className="flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-3xl px-4 py-6 md:px-6">
          {isLoading ? (
            <div className="space-y-3">
              <Skeleton className="h-6 w-2/3" />
              <Skeleton className="h-32 w-full" />
              <Skeleton className="h-20 w-full" />
            </div>
          ) : error ? (
            <ErrorState error={error} onRetry={() => void refetch()} title="Could not load this search" />
          ) : !data ? (
            <EmptyState icon={SearchX} title="Search not found" description="It may have been deleted." />
          ) : (
            <div className="space-y-6">
              <div>
                <h1 className="text-title font-medium text-ink">{data.query}</h1>
                <p className="mt-1 text-caption text-soft">
                  {data.sources.length} sources · {data.status.toLowerCase()}
                  {data.latencyMs ? ` · retrieved in ${data.latencyMs} ms` : ""}
                </p>
              </div>

              <SearchAnswer
                answer={assistantMessage?.content ?? ""}
                sources={data.sources}
                streaming={false}
              />

              {data.relatedQuestions.length > 0 ? (
                <section>
                  <h2 className="text-caption font-medium uppercase tracking-[0.08em] text-soft">
                    Related questions
                  </h2>
                  <div className="mt-2.5 flex flex-wrap gap-2">
                    {data.relatedQuestions.map((question) => (
                      <button
                        key={question}
                        type="button"
                        onClick={() => router.push(`/search?q=${encodeURIComponent(question)}`)}
                        className="rounded-pill border border-hairline bg-surface px-3 py-1.5 text-caption text-muted transition-colors hover:border-soft/50 hover:text-ink"
                      >
                        {question}
                      </button>
                    ))}
                  </div>
                </section>
              ) : null}

              <Button variant="secondary" onClick={() => router.push("/search")}>
                <Globe className="size-4" /> New search
              </Button>
            </div>
          )}
        </div>
      </div>
    </>
  );
}
