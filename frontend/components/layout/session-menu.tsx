"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { Archive, MoreHorizontal, Pencil, Pin, PinOff, Trash2 } from "lucide-react";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { Dialog, DialogContent } from "@/components/ui/dialog";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { useDeleteSession, useUpdateSession } from "@/lib/hooks/use-conversations";
import { cn } from "@/lib/utils";

interface Props {
  id: string;
  title: string;
  pinned?: boolean;
  archived?: boolean;
  active: boolean;
}

/**
 * Per-session actions, Perplexity style: pin, rename, archive, delete. Destructive actions ask first.
 */
export function SessionMenu({ id, title, pinned, archived, active }: Props) {
  const router = useRouter();
  const update = useUpdateSession();
  const remove = useDeleteSession();
  const [renaming, setRenaming] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [draft, setDraft] = useState(title);

  const saveTitle = () => {
    if (!draft.trim()) return;
    update.mutate({ id, title: draft.trim() });
    setRenaming(false);
  };

  return (
    <>
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <button
            type="button"
            aria-label={`Actions for ${title}`}
            onClick={(event) => {
              event.preventDefault();
              event.stopPropagation();
            }}
            className={cn(
              "flex size-6 items-center justify-center rounded-md text-soft transition-all hover:bg-surface hover:text-ink",
              "focus-visible:opacity-100 group-hover/session:opacity-100",
              active ? "opacity-100" : "opacity-0",
            )}
          >
            <MoreHorizontal className="size-3.5" />
          </button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="start" className="w-44">
          <DropdownMenuItem onSelect={() => update.mutate({ id, pinned: !pinned })}>
            {pinned ? <PinOff className="size-3.5" /> : <Pin className="size-3.5" />}
            {pinned ? "Unpin" : "Pin"}
          </DropdownMenuItem>
          <DropdownMenuItem
            onSelect={() => {
              setDraft(title);
              setRenaming(true);
            }}
          >
            <Pencil className="size-3.5" /> Rename
          </DropdownMenuItem>
          <DropdownMenuItem onSelect={() => update.mutate({ id, archived: !archived })}>
            <Archive className="size-3.5" /> {archived ? "Unarchive" : "Archive"}
          </DropdownMenuItem>
          <DropdownMenuSeparator />
          <DropdownMenuItem destructive onSelect={() => setDeleting(true)}>
            <Trash2 className="size-3.5" /> Delete
          </DropdownMenuItem>
        </DropdownMenuContent>
      </DropdownMenu>

      <Dialog open={renaming} onOpenChange={setRenaming}>
        <DialogContent title="Rename session" description="Give this conversation a name you will recognise.">
          <Input
            value={draft}
            onChange={(event) => setDraft(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter") saveTitle();
            }}
            aria-label="Session title"
            autoFocus
          />
          <div className="mt-4 flex justify-end gap-2">
            <Button variant="ghost" onClick={() => setRenaming(false)}>
              Cancel
            </Button>
            <Button variant="primary" onClick={saveTitle} disabled={!draft.trim() || update.isPending}>
              Save
            </Button>
          </div>
        </DialogContent>
      </Dialog>

      <Dialog open={deleting} onOpenChange={setDeleting}>
        <DialogContent
          title="Delete this session?"
          description={`"${title}" and its messages will be removed. This cannot be undone.`}
        >
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={() => setDeleting(false)}>
              Cancel
            </Button>
            <Button
              variant="primary"
              className="bg-danger text-white hover:bg-danger/90"
              disabled={remove.isPending}
              onClick={() =>
                remove.mutate(id, {
                  onSuccess: () => {
                    setDeleting(false);
                    if (active) router.replace("/");
                  },
                })
              }
            >
              {remove.isPending ? "Deleting…" : "Delete"}
            </Button>
          </div>
        </DialogContent>
      </Dialog>
    </>
  );
}
