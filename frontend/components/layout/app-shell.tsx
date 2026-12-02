"use client";

import { useEffect } from "react";
import { useRouter } from "next/navigation";
import { Loader2 } from "lucide-react";
import { Sidebar } from "@/components/layout/sidebar";
import { VerificationBanner } from "@/components/layout/verification-banner";
import { refreshAccessToken } from "@/lib/api/client";
import { useAuthStore } from "@/lib/stores/auth-store";
import { useUiStore } from "@/lib/stores/ui-store";
import { cn } from "@/lib/utils";

export function AppShell({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const status = useAuthStore((state) => state.status);
  const setStatus = useAuthStore((state) => state.setStatus);
  const sidebarOpen = useUiStore((state) => state.sidebarOpen);
  const toggleSidebar = useUiStore((state) => state.toggleSidebar);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      if (useAuthStore.getState().accessToken) {
        setStatus("authenticated");
        return;
      }
      const token = await refreshAccessToken();
      if (cancelled) return;
      if (token) {
        setStatus("authenticated");
      } else {
        setStatus("anonymous");
        router.replace("/login");
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [router, setStatus]);

  if (status !== "authenticated") {
    return (
      <div className="flex min-h-dvh items-center justify-center bg-canvas">
        <div className="flex items-center gap-2 text-small text-soft">
          <Loader2 className="size-4 animate-spin" /> Restoring your session…
        </div>
      </div>
    );
  }

  return (
    <div className="flex h-dvh overflow-hidden bg-canvas">
      <div className="hidden md:block">
        <Sidebar />
      </div>

      {sidebarOpen ? (
        <div className="fixed inset-0 z-40 md:hidden">
          <button
            type="button"
            aria-label="Close navigation"
            className="absolute inset-0 bg-ink/30"
            onClick={() => toggleSidebar(false)}
          />
          <div className="absolute inset-y-0 left-0 animate-fade-up shadow-raised">
            <Sidebar />
          </div>
        </div>
      ) : null}

      <main className={cn("flex min-w-0 flex-1 flex-col")}>{children}</main>
    </div>
  );
}
