"use client";

import { useEffect, useRef, useState } from "react";
import { useRouter } from "next/navigation";
import { Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api/client";
import { authApi } from "@/lib/api/endpoints";
import { useAuthStore } from "@/lib/stores/auth-store";

declare global {
  interface Window {
    google?: {
      accounts: {
        id: {
          initialize: (config: { client_id: string; callback: (response: { credential: string }) => void }) => void;
          renderButton: (element: HTMLElement, options: Record<string, unknown>) => void;
        };
      };
    };
  }
}

const GOOGLE_CLIENT_ID = process.env.NEXT_PUBLIC_GOOGLE_CLIENT_ID ?? "";

/**
 * Social sign-in. Google works as soon as NEXT_PUBLIC_GOOGLE_CLIENT_ID is set; the other providers
 * stay disabled with the exact reason instead of pretending to be wired up.
 */
export function SocialAuth() {
  const router = useRouter();
  const setSession = useAuthStore((state) => state.setSession);
  const googleSlot = useRef<HTMLDivElement>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!GOOGLE_CLIENT_ID) return;
    const existing = document.getElementById("google-identity");
    const setup = () => {
      if (!window.google || !googleSlot.current) return;
      window.google.accounts.id.initialize({
        client_id: GOOGLE_CLIENT_ID,
        callback: async (response) => {
          setBusy(true);
          setError(null);
          try {
            const session = await authApi.googleLogin(response.credential);
            setSession(session);
            router.replace("/");
          } catch (caught) {
            setError(caught instanceof ApiError ? caught.message : "Google sign-in failed.");
          } finally {
            setBusy(false);
          }
        },
      });
      window.google.accounts.id.renderButton(googleSlot.current, {
        theme: "outline",
        size: "large",
        shape: "pill",
        text: "continue_with",
        width: 340,
      });
    };
    if (existing) {
      setup();
      return;
    }
    const script = document.createElement("script");
    script.id = "google-identity";
    script.src = "https://accounts.google.com/gsi/client";
    script.async = true;
    script.defer = true;
    script.onload = setup;
    document.head.appendChild(script);
  }, [router, setSession]);

  return (
    <div className="space-y-2">
      {GOOGLE_CLIENT_ID ? (
        <div ref={googleSlot} className="flex h-10 w-full items-center justify-center [&>div]:w-full" />
      ) : (
        <Button
          type="button"
          variant="secondary"
          className="w-full"
          disabled
          title="Set NEXT_PUBLIC_GOOGLE_CLIENT_ID and GOOGLE_CLIENT_ID to enable Google sign-in"
        >
          <GoogleMark /> Continue with Google
        </Button>
      )}

      <Button
        type="button"
        variant="secondary"
        className="w-full"
        disabled
        title="LinkedIn sign-in needs LINKEDIN_CLIENT_ID and LINKEDIN_CLIENT_SECRET"
      >
        <LinkedInMark /> Continue with LinkedIn
      </Button>

      {busy ? (
        <p className="flex items-center justify-center gap-1.5 text-caption text-soft">
          <Loader2 className="size-3 animate-spin" /> Signing you in…
        </p>
      ) : null}
      {error ? <p className="text-center text-caption text-danger">{error}</p> : null}
      {!GOOGLE_CLIENT_ID ? (
        <p className="text-center text-caption text-soft">
          Social sign-in activates once the provider client IDs are configured.
        </p>
      ) : null}

      <div className="flex items-center gap-3 py-1">
        <span className="h-px flex-1 bg-hairline" />
        <span className="text-caption text-soft">or</span>
        <span className="h-px flex-1 bg-hairline" />
      </div>
    </div>
  );
}

function GoogleMark() {
  return (
    <svg viewBox="0 0 24 24" className="size-4" aria-hidden>
      <path fill="#4285F4" d="M23.5 12.3c0-.8-.1-1.6-.2-2.3H12v4.5h6.4a5.5 5.5 0 0 1-2.4 3.6v3h3.9c2.3-2.1 3.6-5.2 3.6-8.8Z" />
      <path fill="#34A853" d="M12 24c3.2 0 5.9-1.1 7.9-2.9l-3.9-3a7.2 7.2 0 0 1-10.7-3.8H1.3v3.1A12 12 0 0 0 12 24Z" />
      <path fill="#FBBC05" d="M5.3 14.3a7.2 7.2 0 0 1 0-4.6V6.6H1.3a12 12 0 0 0 0 10.8l4-3.1Z" />
      <path fill="#EA4335" d="M12 4.8c1.8 0 3.4.6 4.6 1.8l3.5-3.5A12 12 0 0 0 1.3 6.6l4 3.1A7.2 7.2 0 0 1 12 4.8Z" />
    </svg>
  );
}

function LinkedInMark() {
  return (
    <svg viewBox="0 0 24 24" className="size-4" aria-hidden>
      <path
        fill="#0A66C2"
        d="M4.98 3.5a2.5 2.5 0 1 1 0 5 2.5 2.5 0 0 1 0-5ZM3 9h4v12H3V9Zm7 0h3.8v1.7h.1c.5-1 1.8-2 3.7-2 4 0 4.7 2.5 4.7 5.8V21h-4v-5.6c0-1.3 0-3-1.9-3s-2.1 1.4-2.1 2.9V21h-4V9Z"
      />
    </svg>
  );
}
