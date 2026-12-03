"use client";

import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { FileText, FolderPlus, Loader2, Trash2, Upload } from "lucide-react";
import { PageHeader } from "@/components/layout/page-header";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ErrorState } from "@/components/common/error-state";
import { filesApi, projectsApi } from "@/lib/api/endpoints";
import type { Project } from "@/lib/types";

/**
 * A project is a named context. Its documents are read on every request that belongs to it, so the
 * material survives a model switch.
 */
export default function ProjectsPage() {
  const queryClient = useQueryClient();
  const [name, setName] = useState("");
  const [selected, setSelected] = useState<Project | null>(null);
  const [uploading, setUploading] = useState(false);

  const projects = useQuery({ queryKey: ["projects"], queryFn: projectsApi.list });
  const detail = useQuery({
    queryKey: ["project", selected?.id],
    queryFn: () => projectsApi.detail(selected!.id),
    enabled: Boolean(selected),
  });

  const create = useMutation({
    mutationFn: () => projectsApi.create(name.trim()),
    onSuccess: async (project) => {
      setName("");
      setSelected(project);
      await queryClient.invalidateQueries({ queryKey: ["projects"] });
    },
  });

  const removeProject = useMutation({
    mutationFn: (id: string) => projectsApi.remove(id),
    onSuccess: async () => {
      setSelected(null);
      await queryClient.invalidateQueries({ queryKey: ["projects"] });
    },
  });

  const attach = async (file: File) => {
    if (!selected) return;
    setUploading(true);
    try {
      const uploaded = await filesApi.upload(file);
      await projectsApi.addDocument(selected.id, uploaded.id);
      await queryClient.invalidateQueries({ queryKey: ["project", selected.id] });
      await queryClient.invalidateQueries({ queryKey: ["projects"] });
    } finally {
      setUploading(false);
    }
  };

  return (
    <>
      <PageHeader title="Projects" subtitle="Documents that stay in context, whichever model you pick" />
      <div className="flex-1 overflow-y-auto">
        <div className="mx-auto grid w-full max-w-5xl gap-6 px-4 py-8 md:grid-cols-[280px_1fr] md:px-6">
          <section className="space-y-3">
            <div className="hairline-card space-y-2 p-3">
              <Input
                value={name}
                onChange={(event) => setName(event.target.value)}
                placeholder="Project name"
                aria-label="Project name"
                className="h-9"
              />
              <Button
                variant="primary"
                size="sm"
                className="w-full"
                disabled={!name.trim() || create.isPending}
                onClick={() => create.mutate()}
              >
                {create.isPending ? <Loader2 className="size-3.5 animate-spin" /> : <FolderPlus className="size-3.5" />}
                Create project
              </Button>
            </div>

            {projects.isError ? <ErrorState error={projects.error} title="Could not load projects" /> : null}

            <ul className="space-y-1">
              {(projects.data ?? []).map((project) => (
                <li key={project.id}>
                  <button
                    type="button"
                    onClick={() => setSelected(project)}
                    className={
                      "flex w-full items-center justify-between gap-2 rounded-lg px-2.5 py-2 text-left text-small transition-colors " +
                      (selected?.id === project.id
                        ? "bg-surface-muted text-ink"
                        : "text-muted hover:bg-surface-muted hover:text-ink")
                    }
                  >
                    <span className="truncate">{project.name}</span>
                    <span className="text-caption text-soft">{project.documentCount}</span>
                  </button>
                </li>
              ))}
              {!projects.isLoading && !(projects.data ?? []).length ? (
                <li className="px-2.5 py-2 text-caption text-soft">No projects yet.</li>
              ) : null}
            </ul>
          </section>

          <section className="space-y-3">
            {selected ? (
              <>
                <div className="flex items-center justify-between gap-3">
                  <div className="min-w-0">
                    <h2 className="truncate text-title font-medium text-ink">{selected.name}</h2>
                    <p className="text-caption text-soft">
                      {(detail.data?.documents ?? []).length} document(s) in context
                    </p>
                  </div>
                  <Button
                    variant="ghost"
                    size="sm"
                    className="text-danger"
                    onClick={() => removeProject.mutate(selected.id)}
                  >
                    <Trash2 className="size-3.5" /> Delete
                  </Button>
                </div>

                <label className="flex cursor-pointer items-center justify-center gap-2 rounded-card border border-dashed border-hairline bg-surface px-4 py-6 text-small text-muted transition-colors hover:border-soft/60 hover:text-ink">
                  {uploading ? <Loader2 className="size-4 animate-spin" /> : <Upload className="size-4" />}
                  Upload a document (txt, md, csv, json, code)
                  <input
                    type="file"
                    className="hidden"
                    onChange={(event) => {
                      const file = event.target.files?.[0];
                      if (file) void attach(file);
                      event.target.value = "";
                    }}
                  />
                </label>

                <ul className="space-y-2">
                  {(detail.data?.documents ?? []).map((doc) => (
                    <li
                      key={doc.id}
                      className="flex items-center justify-between gap-3 rounded-card border border-hairline bg-surface px-3 py-2"
                    >
                      <span className="flex min-w-0 items-center gap-2 text-small text-ink">
                        <FileText className="size-3.5 shrink-0 text-soft" />
                        <span className="truncate">{doc.filename}</span>
                      </span>
                      <button
                        type="button"
                        aria-label={`Remove ${doc.filename}`}
                        className="text-soft transition-colors hover:text-danger"
                        onClick={async () => {
                          await projectsApi.removeDocument(selected.id, doc.id);
                          await queryClient.invalidateQueries({ queryKey: ["project", selected.id] });
                        }}
                      >
                        <Trash2 className="size-3.5" />
                      </button>
                    </li>
                  ))}
                </ul>
              </>
            ) : (
              <div className="rounded-card border border-hairline bg-surface p-8 text-center">
                <p className="text-small text-muted">Select a project, or create one to hold its documents.</p>
              </div>
            )}
          </section>
        </div>
      </div>
    </>
  );
}
