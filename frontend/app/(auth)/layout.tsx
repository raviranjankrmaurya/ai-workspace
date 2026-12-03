import Link from "next/link";

export default function AuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="flex min-h-dvh flex-col bg-canvas">
      <header className="flex h-16 items-center px-6">
        <Link href="/" className="flex items-center gap-2.5">
          <span className="flex size-7 items-center justify-center rounded-[9px] bg-ink">
            <span className="size-2 rounded-[2px] bg-canvas" />
          </span>
          <span className="text-small font-medium tracking-tight text-ink">Ratvic</span>
        </Link>
      </header>
      <main className="flex flex-1 items-center justify-center px-5 pb-24">{children}</main>
      <footer className="pb-6 text-center text-caption text-soft">
        Multi-model chat, grounded search and documents. No fabricated answers.
      </footer>
    </div>
  );
}
