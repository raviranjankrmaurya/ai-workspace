"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState } from "react";
import { MoreHorizontal, Pencil, Trash2, MessageSquare, Globe } from "lucide-react";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Dialog, DialogContent, DialogTrigger } from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { cn, formatRelativeTime } from "@/lib/utils";
import { useDeleteChat, useDeleteSearch, useRenameConversation } from "@/lib/hooks/use-conversations";

export interface HistoryEntry {
  id: string;
  title: string;
  href: string;
  updatedAt: string;
  meta?: string;
}

export function HistorySection({
  label,
  kind,
  entries,
  loading,
  emptyLabel,
}: {
  label: string;
  kind: "chat" | "search";
  entries: HistoryEntry[];
  loading: boolean;
  emptyLabel: string;
}) {
  const pathname = usePathname();
  const rename = useRenameConversation();
  const deleteChat = useDeleteChat();
  const deleteSearch = useDeleteSearch();
  const [renaming, setRenaming] = useState<HistoryEntry | null>(null);
  const [draftTitle, setDraftTitle] = useState("");

  return (
    <section className="px-2">
      <div className="flex items-center justify-between px-2 py-1.5">
        <h2 className="text-caption font-medium uppercase tracking-[0.08em] text-soft">{label}</h2>
        <span className="text-caption text-soft">{entries.length || ""}</span>
      </div>

      {loading ? (
        <div className="space-y-1 px-1">
          <Skeleton className="h-7 w-full" />
          <Skeleton className="h-7 w-4/5" />
          <Skeleton className="h-7 w-3/5" />
        </div>
      ) : entries.length === 0 ? (
        <p className="px-2 py-1.5 text-caption text-soft">{emptyLabel}</p>
      ) : (
        <ul className="space-y-0.5">
          {entries.map((entry) => {
            const active = pathname === entry.href;
            return (
              <li key={entry.id} className="group relative">
                <Link
                  href={entry.href}
                  className={cn(
                    "flex items-center gap-2 rounded-lg px-2 py-[7px] pr-8 text-small transition-colors",
                    active ? "bg-surface-muted text-ink" : "text-muted hover:bg-surface-muted hover:text-ink",
                  )}
                  title={`${entry.title} · ${formatRelativeTime(entry.updatedAt)}`}
                >
                  {kind === "chat" ? (
                    <MessageSquare className="size-3.5 shrink-0 text-soft" strokeWidth={1.7} />
                  ) : (
                    <Globe className="size-3.5 shrink-0 text-soft" strokeWidth={1.7} />
                  )}
                  <span className="truncate">{entry.title}</span>
                </Link>

                <div className="absolute right-1 top-1/2 -translate-y-1/2 opacity-0 transition-opacity focus-within:opacity-100 group-hover:opacity-100">
                  <DropdownMenu>
                    <DropdownMenuTrigger asChild>
                      <Button variant="ghost" size="icon-sm" aria-label={`Actions for ${entry.title}`}>
                        <MoreHorizontal className="size-3.5" />
                      </Button>
                    </DropdownMenuTrigger>
                    <DropdownMenuContent align="end" className="w-44">
                      {kind === "chat" ? (
                        <DropdownMenuItem
                          onSelect={() => {
                            setRenaming(entry);
                            setDraftTitle(entry.title);
                          }}
                        >
                          <Pencil className="size-3.5" /> Rename
                        </DropdownMenuItem>
                      ) : null}
                      <DropdownMenuItem
                        destructive
                        onSelect={() =>
                          kind === "chat" ? deleteChat.mutate(entry.id) : deleteSearch.mutate(entry.id)
                        }
                      >
                        <Trash2 className="size-3.5" /> Delete
                      </DropdownMenuItem>
                    </DropdownMenuContent>
                  </DropdownMenu>
                </div>
              </li>
            );
          })}
        </ul>
      )}

      <Dialog open={renaming !== null} onOpenChange={(open) => !open && setRenaming(null)}>
        <DialogContent title="Rename conversation" description="The new title appears in your history.">
          <form
            className="space-y-4"
            onSubmit={(event) => {
              event.preventDefault();
              if (!renaming || !draftTitle.trim()) return;
              rename.mutate({ id: renaming.id, title: draftTitle.trim() });
              setRenaming(null);
            }}
          >
            <Input value={draftTitle} onChange={(event) => setDraftTitle(event.target.value)} autoFocus />
            <div className="flex justify-end gap-2">
              <DialogTrigger asChild>
                <Button type="button" variant="ghost">
                  Cancel
                </Button>
              </DialogTrigger>
              <Button type="submit" variant="primary" disabled={rename.isPending}>
                Save
              </Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>
    </section>
  );
}
