export function AuthCard({
  title,
  subtitle,
  children,
  footer,
}: {
  title: string;
  subtitle: string;
  children: React.ReactNode;
  footer: React.ReactNode;
}) {
  return (
    <div className="w-full max-w-[380px] animate-fade-up">
      <h1 className="text-[26px] font-medium leading-tight tracking-tight text-ink">{title}</h1>
      <p className="mt-1.5 text-small text-muted">{subtitle}</p>
      <div className="mt-7 space-y-4">{children}</div>
      <div className="mt-6 text-small text-muted">{footer}</div>
    </div>
  );
}
