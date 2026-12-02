"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { CheckCircle2, Loader2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { ApiError } from "@/lib/api/client";
import { verificationApi } from "@/lib/api/endpoints";
import { useAuthStore } from "@/lib/stores/auth-store";

function VerifyInner() {
  const params = useSearchParams();
  const token = params.get("token") ?? "";
  const signedInUser = useAuthStore((state) => state.user);
  const [state, setState] = useState<"working" | "done" | "error">(token ? "working" : "error");
  const [error, setError] = useState("");
  const emailParam = params.get("email") ?? "";
  const pending = params.get("pending") === "1";
  const [email, setEmail] = useState(emailParam || signedInUser?.email || "");
  const [otp, setOtp] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const submitCode = async (event: React.FormEvent) => {
    event.preventDefault();
    setSubmitting(true);
    setError("");
    try {
      await verificationApi.verifyOtp(email.trim(), otp.trim());
      setState("done");
    } catch (caught) {
      setState("error");
      setError(caught instanceof ApiError ? caught.message : "Verification failed.");
    } finally {
      setSubmitting(false);
    }
  };

  useEffect(() => {
    if (!token) {
      return;
    }
    let cancelled = false;
    (async () => {
      try {
        await verificationApi.verify(token);
        if (!cancelled) setState("done");
      } catch (caught) {
        if (!cancelled) {
          setState("error");
          setError(caught instanceof ApiError ? caught.message : "Verification failed.");
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [token]);

  return (
    <div className="mx-auto w-full max-w-md px-5 py-14 text-center">
      <span className="mx-auto flex size-10 items-center justify-center rounded-[12px] bg-ink">
        <span className="size-2.5 rounded-[2px] bg-canvas" />
      </span>

      {state === "working" ? (
        <>
          <Loader2 className="mx-auto mt-6 size-5 animate-spin text-soft" />
          <h1 className="mt-3 text-title font-medium text-ink">Verifying your email</h1>
          <p className="mt-1.5 text-small text-muted">One moment.</p>
        </>
      ) : state === "done" ? (
        <>
          <CheckCircle2 className="mx-auto mt-6 size-6 text-success" />
          <h1 className="mt-3 text-title font-medium text-ink">Email confirmed</h1>
          <p className="mt-1.5 text-small text-muted">Your account is verified. You can close this tab.</p>
          <Button variant="primary" className="mt-5" asChild>
            <Link href="/">Open Ratvic</Link>
          </Button>
          <p className="mt-3 text-caption text-soft">
            Account verified — ab aap poora workspace use kar sakte hain.
          </p>
        </>
      ) : (
        <>
          <h1 className="mt-6 text-title font-medium text-ink">
            {pending ? "Check your email" : "Enter your code"}
          </h1>
          <p className="mt-1.5 text-small text-muted">
            {pending
              ? `Humne ${emailParam || "aapke email"} par 6-digit code bheja hai. Neeche daal ke account verify kar lein.`
              : "Email me 6-digit code hai. Link par click karna ho to wahi khol lein."}
          </p>
          {error ? <p className="mt-2 text-caption text-danger">{error}</p> : null}
          <form onSubmit={submitCode} className="mt-5 space-y-3 text-left" noValidate>
            <div className="space-y-1.5">
              <Label htmlFor="email">Email</Label>
              <Input
                id="email"
                type="email"
                autoComplete="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                placeholder="you@example.com"
                required
              />
            </div>
            <div className="space-y-1.5">
              <Label htmlFor="otp">Six-digit code</Label>
              <Input
                id="otp"
                inputMode="numeric"
                autoComplete="one-time-code"
                maxLength={6}
                value={otp}
                onChange={(event) => setOtp(event.target.value.replace(/\D/g, "").slice(0, 6))}
                placeholder="123456"
                className="text-center text-lg tracking-[0.5em]"
                required
              />
            </div>
            <Button
              type="submit"
              variant="primary"
              className="w-full"
              disabled={submitting || otp.length !== 6 || !email.trim()}
            >
              {submitting ? "Verifying…" : "Verify email"}
            </Button>
          </form>
          <p className="mt-4 text-caption text-soft">
            Code nahi mila?{" "}
            <Link href="/settings" className="text-accent hover:underline">
              Settings se dobara bhejein
            </Link>
            {" · "}
            <Link href="/" className="text-accent hover:underline">
              Abhi skip karein
            </Link>
          </p>
        </>
      )}
    </div>
  );
}

export default function VerifyEmailPage() {
  return (
    <Suspense fallback={<div className="py-14 text-center text-small text-soft">Loading…</div>}>
      <VerifyInner />
    </Suspense>
  );
}
