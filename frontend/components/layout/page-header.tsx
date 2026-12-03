"use client";

import { Menu } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ThemeToggle } from "@/components/common/theme-toggle";
import { useUiStore } from "@/lib/stores/ui-store";

export function PageHeader({
  title,
  subtitle,
  actions,
}: {
  title: string;
  subtitle?: string;
  actions?: React.ReactNode;
}) {
  const toggleSidebar = useUiStore((state) => state.toggleSidebar);

  return (
    <header className="flex h-14 shrink-0 items-center gap-3 border-b border-hairline bg-canvas/80 px-3 backdrop-blur md:px-5">
      <Button
        variant="ghost"
        size="icon"
        className="md:hidden"
        aria-label="Open navigation"
        onClick={() => toggleSidebar(true)}
      >
        <Menu className="size-4" />
      </Button>
      <div className="min-w-0 flex-1">
        <h1 className="truncate text-small font-medium text-ink">{title}</h1>
        {subtitle ? <p className="hidden truncate text-caption text-soft sm:block">{subtitle}</p> : null}
      </div>
      <div className="flex items-center gap-1.5">
        {actions}
        <ThemeToggle />
      </div>
    </header>
  );
}
