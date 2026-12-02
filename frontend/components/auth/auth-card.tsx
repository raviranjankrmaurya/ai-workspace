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
    <div className="w-full max-w-[400px]">
      <h1 className="text-headline font-medium tracking-tight text-ink">{title}</h1>
      <p className="mt-2 text-small text-muted">{subtitle}</p>
      <div className="mt-7 space-y-4">{children}</div>
      <div className="mt-6 text-small text-muted">{footer}</div>
    </div>
  );
}
