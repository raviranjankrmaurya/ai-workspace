import Link from "next/link";
import { ArrowLeft, type LucideIcon } from "lucide-react";
import { Badge } from "@/components/ui/badge";

export function ComingSoon({
  icon: Icon,
  title,
  summary,
  planned,
}: {
  icon: LucideIcon;
  title: string;
  summary: string;
  planned: string[];
}) {
  return (
    <div className="mx-auto flex w-full max-w-2xl flex-col px-6 py-14">
      <Badge tone="accent" className="w-fit">
        Coming soon
      </Badge>
      <div className="mt-5 flex items-center gap-3">
        <span className="flex size-10 items-center justify-center rounded-card border border-hairline bg-surface">
          <Icon className="size-[18px] text-muted" strokeWidth={1.6} />
        </span>
        <h1 className="text-headline font-medium tracking-tight text-ink">{title}</h1>
      </div>
      <p className="mt-3 max-w-xl text-body text-muted">{summary}</p>

      <div className="mt-8 hairline-card p-5">
        <h2 className="text-caption font-medium uppercase tracking-wide text-soft">Planned scope</h2>
        <ul className="mt-3 space-y-2 text-small text-muted">
          {planned.map((item) => (
            <li key={item} className="flex gap-2.5">
              <span className="mt-[7px] size-1 shrink-0 rounded-full bg-soft" />
              <span>{item}</span>
            </li>
          ))}
        </ul>
      </div>

      <p className="mt-6 text-small text-soft">
        This surface is navigation-ready but intentionally not implemented, so nothing here is a dead
        control that pretends to work.
      </p>

      <Link
        href="/chat"
        className="mt-6 inline-flex w-fit items-center gap-1.5 text-small text-accent hover:underline"
      >
        <ArrowLeft className="size-3.5" /> Back to AI Chat
      </Link>
    </div>
  );
}
