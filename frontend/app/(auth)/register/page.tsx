"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { Loader2 } from "lucide-react";
import { AuthCard } from "@/components/auth/auth-card";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { ErrorState } from "@/components/common/error-state";
import { authApi } from "@/lib/api/endpoints";
import { useAuthStore } from "@/lib/stores/auth-store";

const schema = z
  .object({
    displayName: z.string().min(2, "Use at least 2 characters").max(120),
    email: z.string().min(1, "Email is required").email("Enter a valid email address"),
    password: z
      .string()
      .min(10, "Use at least 10 characters")
      .regex(/[A-Za-z]/, "Include at least one letter")
      .regex(/\d/, "Include at least one digit"),
    confirmPassword: z.string(),
  })
  .refine((values) => values.password === values.confirmPassword, {
    path: ["confirmPassword"],
    message: "Passwords do not match",
  });

type FormValues = z.infer<typeof schema>;

export default function RegisterPage() {
  const router = useRouter();
  const setSession = useAuthStore((state) => state.setSession);
  const [error, setError] = useState<unknown>(null);
  const [notice, setNotice] = useState<{ sent: boolean; message: string } | null>(null);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { displayName: "", email: "", password: "", confirmPassword: "" },
  });

  const onSubmit = handleSubmit(async (values) => {
    setError(null);
    try {
      const session = await authApi.register({
        email: values.email,
        password: values.password,
        displayName: values.displayName,
      });
      setSession(session);
      const verification = session.verification;
      if (verification && !verification.sent) {
        // Say it plainly instead of pretending a mail went out.
        setNotice({ sent: false, message: verification.message });
        return;
      }
      // OTP is part of sign-up: land on the code screen, not on the chat.
      router.replace(`/verify-email?email=${encodeURIComponent(values.email)}&pending=1`);
    } catch (caught) {
      setError(caught);
    }
  });

  return (
    <AuthCard
      title="Create your account"
      subtitle="Chat, search the web with citations, and generate documents."
      footer={
        <>
          Already have an account?{" "}
          <Link href="/login" className="text-accent hover:underline">
            Sign in
          </Link>
        </>
      }
    >
      <form onSubmit={onSubmit} className="space-y-4" noValidate>
        {error ? <ErrorState error={error} title="Could not create the account" /> : null}
        {notice ? (
          <div
            className={
              notice.sent
                ? "rounded-card border border-hairline bg-surface-muted px-3.5 py-2.5 text-caption text-muted"
                : "rounded-card border border-danger/25 bg-danger/[0.04] px-3.5 py-2.5 text-caption text-muted"
            }
          >
            <p className={notice.sent ? "text-ink" : "text-danger"}>{notice.message}</p>
            <p className="mt-1">
              {notice.sent
                ? "Code email me 6 digit ka aata hai; app khulne par upar \"Enter code\" se verify kar lein."
                : "Operator fix: Resend me domain verify karke EMAIL_FROM set karein, ya SMTP_HOST/SMTP_USERNAME/SMTP_PASSWORD (Gmail app password) de dein."}
            </p>
            <button
              type="button"
              onClick={() => router.replace("/chat")}
              className="mt-1.5 text-accent hover:underline"
            >
              Continue to Ratvic →
            </button>
          </div>
        ) : null}
        <div className="space-y-1.5">
          <Label htmlFor="displayName">Name</Label>
          <Input id="displayName" placeholder="Raviranjan Kumar" {...register("displayName")} />
          {errors.displayName ? (
            <p className="text-caption text-danger">{errors.displayName.message}</p>
          ) : null}
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="email">Email</Label>
          <Input id="email" type="email" autoComplete="email" placeholder="you@example.com" {...register("email")} />
          {errors.email ? <p className="text-caption text-danger">{errors.email.message}</p> : null}
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="password">Password</Label>
          <Input
            id="password"
            type="password"
            autoComplete="new-password"
            placeholder="At least 10 characters"
            {...register("password")}
          />
          {errors.password ? <p className="text-caption text-danger">{errors.password.message}</p> : null}
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="confirmPassword">Confirm password</Label>
          <Input
            id="confirmPassword"
            type="password"
            autoComplete="new-password"
            placeholder="Repeat your password"
            {...register("confirmPassword")}
          />
          {errors.confirmPassword ? (
            <p className="text-caption text-danger">{errors.confirmPassword.message}</p>
          ) : null}
        </div>
        <Button type="submit" variant="primary" size="lg" className="w-full" disabled={isSubmitting}>
          {isSubmitting ? <Loader2 className="animate-spin" /> : null}
          Create account
        </Button>
      </form>
    </AuthCard>
  );
}
