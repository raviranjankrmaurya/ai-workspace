"use client";

import { useState } from "react";
import Link from "next/link";
import { MailWarning } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api/client";
import { verificationApi } from "@/lib/api/endpoints";
import { useAuthStore } from "@/lib/stores/auth-store";

/** Shown while the account email is unverified; offers a resend with an honest transport state. */
export function VerificationBanner() {
  const user = useAuthStore((state) => state.user);
  const [state, setState] = useState<{ kind: "idle" | "sending" | "ok" | "error"; text?: string }>({
    kind: "idle",
  });

  if (!user || user.emailVerified) {
    return null;
  }

  const resend = async () => {
    setState({ kind: "sending" });
    try {
      const result = await verificationApi.resend();
      setState({ kind: "ok", text: result.message });
    } catch (error) {
      setState({
        kind: "error",
        text: error instanceof ApiError ? error.message : "Could not send the email.",
      });
    }
  };

  return (
    <div className="flex flex-wrap items-center gap-3 border-b border-hairline bg-surface-muted px-4 py-2 text-caption md:px-6">
      <MailWarning className="size-3.5 shrink-0 text-soft" />
      <span className="text-muted">
        {state.text ?? "Confirm your email address to secure your account."}
      </span>
      <Link href="/verify-email" className="ml-auto text-accent hover:underline">
        Enter code
      </Link>
      <Button
        variant="ghost"
        size="sm"
        onClick={() => void resend()}
        disabled={state.kind === "sending"}
      >
        {state.kind === "sending" ? "Sending…" : "Resend email"}
      </Button>
    </div>
  );
}
