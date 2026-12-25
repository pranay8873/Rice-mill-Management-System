import type { ReactNode } from 'react';

type BadgeVariant = 'neutral' | 'brand' | 'grain' | 'success' | 'warning' | 'danger' | 'info';

const variantMap: Record<BadgeVariant, string> = {
  neutral: 'bg-canvas text-ink-secondary border-line',
  brand: 'bg-brand-soft text-brand-dark border-[#cde0d8]',
  grain: 'bg-grain-soft text-[#8a5b14] border-[#edd6b0]',
  success: 'bg-success-soft text-success border-emerald-200',
  warning: 'bg-warning-soft text-warning border-amber-200',
  danger: 'bg-danger-soft text-danger border-red-200',
  info: 'bg-info-soft text-info border-cyan-200',
};

export function Badge({
  variant = 'neutral',
  className = '',
  children,
}: {
  variant?: BadgeVariant;
  className?: string;
  children: ReactNode;
}) {
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold tracking-wide whitespace-nowrap ${variantMap[variant]} ${className}`}
    >
      {children}
    </span>
  );
}
