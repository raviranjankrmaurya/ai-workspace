"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useState } from "react";
import { ArrowUpRight, Bookmark, Compass, EyeOff, FileText, FolderKanban, MessageCircle, MoreHorizontal, Palette, Plug, Plus, Search, Settings, X } from "lucide-react";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Switch } from "@/components/ui/switch";
import { UserMenu } from "@/components/layout/user-menu";
import { SessionMenu } from "@/components/layout/session-menu";
import { useChatConversations, useSearchHistory } from "@/lib/hooks/use-conversations";
import { useUiStore } from "@/lib/stores/ui-store";
import { cn, formatRelativeTime } from "@/lib/utils";

const NAV = [
  { href: "/discover", label: "Discover", icon: Compass },
  { href: "/chats", label: "Chats", icon: MessageCircle },
  { href: "/projects", label: "Projects", icon: FolderKanban },
  { href: "/artifacts", label: "Artifacts", icon: FileText },
  { href: "/research", label: "Plugins", icon: Plug, soon: true },
  { href: "/agents", label: "More", icon: MoreHorizontal, soon: true },
];

interface SessionEntry {
  id: string;
  title: string;
  href: string;
  updatedAt: string;
  kind: "chat" | "search";
  pinned?: boolean;
  archived?: boolean;
}

export function Sidebar() {
  const pathname = usePathname();
  const router = useRouter();
  const closeSidebar = useUiStore((state) => state.toggleSidebar);
  const incognito = useUiStore((state) => state.incognito);
  const setIncognito = useUiStore((state) => state.setIncognito);
  const theme = useUiStore((state) => state.theme);
  const setTheme = useUiStore((state) => state.setTheme);
  const [filter, setFilter] = useState("");
  const chats = useChatConversations(filter || undefined);
  const searches = useSearchHistory(filter || undefined);

  const sessions: SessionEntry[] = [
    ...(chats.data ?? []).map((conversation) => ({
      id: conversation.id,
      title: conversation.title,
      href: `/chat/${conversation.id}`,
      updatedAt: conversation.updatedAt,
      kind: "chat" as const,
      pinned: conversation.pinned,
      archived: conversation.archived,
    })),
    ...(searches.data ?? []).map((item) => ({
      id: item.conversationId,
      title: item.query || item.title,
      href: `/search/${item.conversationId}`,
      updatedAt: item.updatedAt,
      kind: "search" as const,
    })),
  ]
    .sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime())
    .slice(0, 30);

  const loading = chats.isLoading || searches.isLoading;
  const nextTheme = theme === "dark" ? "light" : theme === "light" ? "system" : "dark";

  return (
    <aside className="flex h-full w-[272px] shrink-0 flex-col border-r border-hairline bg-surface">
      <div className="flex items-center justify-between px-4 pb-2 pt-4">
        <Link href="/" className="flex items-center gap-2.5" onClick={() => closeSidebar(false)}>
          <span className="flex size-7 items-center justify-center rounded-[9px] bg-ink">
            <span className="size-2 rounded-[2px] bg-canvas" />
          </span>
          <span className="text-small font-medium tracking-tight text-ink">Ratvic</span>
          {incognito ? (
            <Badge tone="accent" className="gap-1 px-1.5 py-0 text-[10px]">
              <EyeOff className="size-2.5" /> incognito
            </Badge>
          ) : null}
        </Link>
        <Button
          variant="ghost"
          size="icon-sm"
          className="md:hidden"
          aria-label="Close navigation"
          onClick={() => closeSidebar(false)}
        >
          <X className="size-4" />
        </Button>
      </div>

      <div className="px-3 pb-2">
        <Button
          variant="primary"
          className="h-9 w-full justify-start gap-2 pl-3"
          onClick={() => {
            router.push("/");
            closeSidebar(false);
          }}
        >
          <Plus className="size-4" /> New
        </Button>
      </div>

      <nav className="space-y-0.5 px-2">
        {NAV.map((item) => {
          const active = pathname === item.href;
          return (
            <Link
              key={item.href}
              href={item.href}
              onClick={() => closeSidebar(false)}
              className={cn(
                "flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-small transition-colors",
                active ? "bg-surface-muted font-medium text-ink" : "text-muted hover:bg-surface-muted hover:text-ink",
              )}
            >
              <item.icon className="size-4" strokeWidth={1.7} />
              <span className="flex-1">{item.label}</span>
              {item.soon ? <Badge className="px-1.5 py-0 text-[10px]">Soon</Badge> : null}
            </Link>
          );
        })}
      </nav>

      <div className="mt-3 px-3">
        <div className="relative">
          <Search className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-soft" />
          <Input
            value={filter}
            onChange={(event) => setFilter(event.target.value)}
            placeholder="Filter sessions"
            className="h-8 rounded-lg border-transparent bg-surface-muted pl-8 text-caption focus:border-hairline"
            aria-label="Filter sessions"
          />
        </div>
      </div>

      <div className="mt-2 flex-1 overflow-y-auto px-2 pb-3">
        <h2 className="px-2 py-1.5 text-caption font-medium uppercase tracking-[0.08em] text-soft">
          Sessions
        </h2>
        {loading ? (
          <p className="px-2 py-1.5 text-caption text-soft">Loading…</p>
        ) : sessions.length === 0 ? (
          <p className="px-2 py-1.5 text-caption text-soft">
            {filter ? "No matching sessions" : "Nothing yet — ask your first question"}
          </p>
        ) : (
          <ul className="space-y-0.5">
            {sessions.map((session) => (
              <li key={`${session.kind}-${session.id}`} className="group/session relative">
                <Link
                  href={session.href}
                  onClick={() => closeSidebar(false)}
                  title={`${session.title} · ${formatRelativeTime(session.updatedAt)}`}
                  className={cn(
                    "flex items-center gap-2 rounded-lg px-2 py-[7px] pr-8 text-small transition-colors",
                    pathname === session.href
                      ? "bg-surface-muted text-ink"
                      : "text-muted hover:bg-surface-muted hover:text-ink",
                  )}
                >
                  {session.kind === "search" ? (
                    <Compass className="size-3.5 shrink-0 text-soft" strokeWidth={1.7} />
                  ) : (
                    <Bookmark className="size-3.5 shrink-0 text-soft" strokeWidth={1.7} />
                  )}
                  <span className="truncate pr-6">{session.title}</span>
                </Link>
                <div className="absolute right-1 top-1/2 -translate-y-1/2">
                  <SessionMenu
                    id={session.id}
                    title={session.title}
                    pinned={session.pinned}
                    archived={session.archived}
                    active={pathname === session.href}
                  />
                </div>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="border-t border-hairline p-2">
        <button
          type="button"
          onClick={() => setIncognito(!incognito)}
          className="flex w-full items-center gap-2.5 rounded-lg px-2.5 py-2 text-small text-muted transition-colors hover:bg-surface-muted hover:text-ink"
        >
          <EyeOff className="size-4" strokeWidth={1.7} />
          <span className="flex-1 text-left">Incognito</span>
          <Switch checked={incognito} aria-label="Toggle incognito" tabIndex={-1} />
        </button>
        <button
          type="button"
          onClick={() => setTheme(nextTheme)}
          className="flex w-full items-center gap-2.5 rounded-lg px-2.5 py-2 text-small text-muted transition-colors hover:bg-surface-muted hover:text-ink"
        >
          <Palette className="size-4" strokeWidth={1.7} />
          <span className="flex-1 text-left">Appearance</span>
          <span className="text-caption capitalize text-soft">{theme}</span>
        </button>
        <Link
          href="/settings"
          onClick={() => closeSidebar(false)}
          className={cn(
            "flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-small text-muted transition-colors hover:bg-surface-muted hover:text-ink",
            pathname === "/settings" && "bg-surface-muted text-ink",
          )}
        >
          <Settings className="size-4" strokeWidth={1.7} /> Settings
        </Link>
        <div className="mt-1">
          <UserMenu />
        </div>
        <a
          href="/diagnose"
          className="mt-1 flex items-center gap-2.5 rounded-lg px-2.5 py-2 text-caption text-soft transition-colors hover:bg-surface-muted hover:text-ink"
        >
          <ArrowUpRight className="size-3.5" strokeWidth={1.7} /> Connection check
        </a>
      </div>
    </aside>
  );
}
