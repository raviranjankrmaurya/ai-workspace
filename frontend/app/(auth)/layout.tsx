import Link from "next/link";
import { CheckCircle2, Globe2, ShieldCheck, Sparkles } from "lucide-react";

const POINTS = [
  {
    icon: Globe2,
    title: "Grounded search, cited",
    body: "Answers carry numbered sources you can open, not confident guesses.",
  },
  {
    icon: Sparkles,
    title: "Any model, your key",
    body: "Run on the deployment's keys or bring your own — encrypted at rest.",
  },
  {
    icon: ShieldCheck,
    title: "Private by default",
    body: "Incognito leaves nothing on the server. Your conversations are yours.",
  },
];

export default function AuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="grid min-h-dvh bg-canvas lg:grid-cols-[1.05fr_1fr]">
      {/* brand panel — desktop only */}
      <aside className="relative hidden overflow-hidden border-r border-hairline bg-surface lg:flex lg:flex-col">
        <div
          aria-hidden
          className="pointer-events-none absolute inset-0 opacity-[0.55]"
          style={{
            background:
              "radial-gradient(680px 420px at 12% 8%, rgba(26,115,232,0.10), transparent 62%), radial-gradient(520px 380px at 88% 92%, rgba(16,24,40,0.06), transparent 60%)",
          }}
        />
        <div
          aria-hidden
          className="pointer-events-none absolute inset-0 opacity-[0.35]"
          style={{
            backgroundImage:
              "linear-gradient(to right, rgba(18,19,23,0.045) 1px, transparent 1px), linear-gradient(to bottom, rgba(18,19,23,0.045) 1px, transparent 1px)",
            backgroundSize: "44px 44px",
            maskImage: "radial-gradient(ellipse at 30% 20%, black, transparent 72%)",
          }}
        />

        <div className="relative flex h-full flex-col justify-between p-10 xl:p-14">
          <Link href="/" className="flex items-center gap-2.5">
            <span className="flex size-8 items-center justify-center rounded-[10px] bg-ink">
              <span className="size-2.5 rounded-[2px] bg-canvas" />
            </span>
            <span className="text-body font-medium tracking-tight text-ink">Ratvic</span>
          </Link>

          <div className="max-w-md">
            <p className="text-caption uppercase tracking-[0.14em] text-soft">AI workspace</p>
            <h1 className="mt-3 text-[34px] font-medium leading-[1.15] tracking-tight text-ink">
              Search, chat and documents — in one place.
            </h1>
            <p className="mt-3 text-small leading-relaxed text-muted">
              Ask a question in search mode and Ratvic reads the web before it answers. Switch to chat mode when
              you want the model alone.
            </p>

            <ul className="mt-8 space-y-4">
              {POINTS.map((point) => (
                <li key={point.title} className="flex gap-3">
                  <span className="mt-0.5 flex size-7 shrink-0 items-center justify-center rounded-lg border border-hairline bg-canvas">
                    <point.icon className="size-3.5 text-muted" strokeWidth={1.7} />
                  </span>
                  <div>
                    <p className="text-small font-medium text-ink">{point.title}</p>
                    <p className="text-caption leading-relaxed text-muted">{point.body}</p>
                  </div>
                </li>
              ))}
            </ul>
          </div>

          <div className="flex items-center gap-2 text-caption text-soft">
            <CheckCircle2 className="size-3.5" strokeWidth={1.7} />
            No fabricated answers — every citation points at a real page.
          </div>
        </div>
      </aside>

      {/* form panel */}
      <div className="flex min-h-dvh flex-col">
        <header className="flex h-16 items-center px-5 lg:hidden">
          <Link href="/" className="flex items-center gap-2.5">
            <span className="flex size-7 items-center justify-center rounded-[9px] bg-ink">
              <span className="size-2 rounded-[2px] bg-canvas" />
            </span>
            <span className="text-small font-medium tracking-tight text-ink">Ratvic</span>
          </Link>
        </header>

        <main className="flex flex-1 items-center justify-center px-5 py-8 lg:px-10">{children}</main>

        <footer className="px-5 pb-6 text-center text-caption text-soft lg:px-10">
          Multi-model chat, grounded search and documents.
        </footer>
      </div>
    </div>
  );
}
