"use client";

import { Suspense, useEffect, useState } from "react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { CheckCircle2, Loader2, XCircle } from "lucide-react";
import { Button } from "@/components/ui/button";
import { ApiError } from "@/lib/api/client";
import { verificationApi } from "@/lib/api/endpoints";

function VerifyInner() {
  const params = useSearchParams();
  const token = params.get("token") ?? "";
  const [state, setState] = useState<"working" | "done" | "error">("working");
  const [error, setError] = useState("");

  useEffect(() => {
    if (!token) {
      setState("error");
      setError("This link has no token. Open the link from your email again.");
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
        </>
      ) : (
        <>
          <XCircle className="mx-auto mt-6 size-6 text-danger" />
          <h1 className="mt-3 text-title font-medium text-ink">Could not verify</h1>
          <p className="mt-1.5 text-small text-muted">{error}</p>
          <Button variant="secondary" className="mt-5" asChild>
            <Link href="/login">Sign in and resend</Link>
          </Button>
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
