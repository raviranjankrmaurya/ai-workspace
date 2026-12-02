"use client";

import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { FileStack } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { ArtifactCard } from "@/components/artifacts/artifact-card";
import { ArtifactViewer } from "@/components/artifacts/artifact-viewer";
import { EmptyState } from "@/components/common/empty-state";
import { ErrorState } from "@/components/common/error-state";
import { Skeleton } from "@/components/ui/skeleton";
import { artifactsApi } from "@/lib/api/endpoints";
import type { Artifact } from "@/lib/types";

export default function ArtifactsPage() {
  const [viewing, setViewing] = useState<Artifact | null>(null);
  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ["artifacts", "all"],
    queryFn: () => artifactsApi.list(),
  });

  return (
    <>
      <PageHeader title="Artifacts" subtitle="Documents Ratvic generated for you" />
      <div className="flex-1 overflow-y-auto">
        <div className="mx-auto w-full max-w-3xl px-4 py-6 md:px-6">
          {isLoading ? (
            <div className="space-y-2">
              <Skeleton className="h-14 w-full" />
              <Skeleton className="h-14 w-full" />
            </div>
          ) : error ? (
            <ErrorState error={error} onRetry={() => void refetch()} title="Could not load artifacts" />
          ) : (data?.length ?? 0) === 0 ? (
            <EmptyState
              icon={FileStack}
              title="No artifacts yet"
              description="Ask something, then use Export in a chat to create a PDF, Word, PowerPoint or HTML file."
            />
          ) : (
            <div className="space-y-2">
              {(data ?? []).map((artifact) => (
                <ArtifactCard key={artifact.id} artifact={artifact} onOpen={setViewing} />
              ))}
            </div>
          )}
        </div>
      </div>
      <ArtifactViewer artifact={viewing} onClose={() => setViewing(null)} />
    </>
  );
}
