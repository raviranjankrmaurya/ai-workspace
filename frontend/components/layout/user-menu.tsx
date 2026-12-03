"use client";

import { useRouter } from "next/navigation";
import { LogOut, Settings, User as UserIcon } from "lucide-react";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { logoutRequest } from "@/lib/api/client";
import { useAuthStore } from "@/lib/stores/auth-store";
import { cn } from "@/lib/utils";

export function UserMenu({ compact = false }: { compact?: boolean }) {
  const user = useAuthStore((state) => state.user);
  const router = useRouter();
  const name = user?.displayName?.trim() || user?.email?.split("@")[0] || "?";
  const initials = name
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() ?? "")
    .join("");
  // Deterministic hue per person, so two accounts never look identical.
  const hue = Array.from(name).reduce((acc, char) => acc + char.charCodeAt(0), 0) % 360;

  const signOut = async () => {
    await logoutRequest();
    router.replace("/login");
  };

  return (
    <DropdownMenu>
      <DropdownMenuTrigger asChild>
        <button
          type="button"
          className={cn(
            "flex w-full items-center gap-2.5 rounded-pill px-2 py-1.5 text-left transition-colors hover:bg-surface-muted",
            compact && "w-auto",
          )}
          aria-label="Account menu"
        >
          <span
            className="flex size-7 shrink-0 items-center justify-center rounded-full text-[11px] font-semibold text-ink"
            style={{ backgroundColor: `hsl(${hue} 55% 92%)`, boxShadow: `inset 0 0 0 1px hsl(${hue} 45% 84%)` }}
          >
            {initials || "?"}
          </span>
          {compact ? null : (
            <span className="min-w-0 flex-1">
              <span className="block truncate text-small text-ink">{user?.displayName ?? "Account"}</span>
              <span className="block truncate text-caption text-soft">{user?.email ?? ""}</span>
            </span>
          )}
        </button>
      </DropdownMenuTrigger>
      <DropdownMenuContent align="start" className="w-60">
        <DropdownMenuLabel>Signed in as</DropdownMenuLabel>
        <div className="px-2.5 pb-2">
          <p className="max-w-[168px] truncate text-small text-ink">{user?.displayName}</p>
          <p className="max-w-[168px] truncate text-caption text-soft">{user?.email}</p>
        </div>
        <DropdownMenuSeparator />
        <DropdownMenuItem onSelect={() => router.push("/settings")}>
          <Settings className="size-3.5" /> Settings
        </DropdownMenuItem>
        <DropdownMenuItem onSelect={() => router.push("/settings#account")}>
          <UserIcon className="size-3.5" /> Profile
        </DropdownMenuItem>
        <DropdownMenuSeparator />
        <DropdownMenuItem destructive onSelect={() => void signOut()}>
          <LogOut className="size-3.5" /> Sign out
        </DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
  );
}
