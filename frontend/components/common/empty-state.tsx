import type { LucideIcon } from "lucide-react";

export function EmptyState({
  icon: Icon,
  title,
  description,
  action,
}: {
  icon: LucideIcon;
  title: string;
  description: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="flex flex-col items-center justify-center px-6 py-16 text-center">
      <div className="flex size-11 items-center justify-center rounded-full border border-hairline bg-surface">
        <Icon className="size-[18px] text-soft" strokeWidth={1.6} />
      </div>
      <h2 className="mt-4 text-title font-medium text-ink">{title}</h2>
      <p className="mt-1.5 max-w-md text-small text-muted">{description}</p>
      {action ? <div className="mt-5">{action}</div> : null}
    </div>
  );
}
