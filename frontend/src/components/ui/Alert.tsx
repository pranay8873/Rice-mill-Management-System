import type { ReactNode } from 'react';
import { AlertCircle, AlertTriangle, CheckCircle2, Info } from 'lucide-react';

type AlertVariant = 'info' | 'success' | 'warning' | 'error';

const styles: Record<AlertVariant, { box: string; icon: ReactNode }> = {
  info: {
    box: 'border-[#cde0d8] bg-brand-soft/60 text-brand-dark',
    icon: <Info className="h-4.5 w-4.5 shrink-0 text-brand" />,
  },
  success: {
    box: 'border-emerald-200 bg-success-soft text-success',
    icon: <CheckCircle2 className="h-4.5 w-4.5 shrink-0 text-emerald-600" />,
  },
  warning: {
    box: 'border-amber-200 bg-warning-soft text-warning',
    icon: <AlertTriangle className="h-4.5 w-4.5 shrink-0 text-amber-600" />,
  },
  error: {
    box: 'border-red-200 bg-danger-soft text-danger',
    icon: <AlertCircle className="h-4.5 w-4.5 shrink-0 text-red-600" />,
  },
};

export function Alert({
  variant = 'info',
  title,
  children,
  className = '',
}: {
  variant?: AlertVariant;
  title?: string;
  children: ReactNode;
  className?: string;
}) {
  const config = styles[variant];
  return (
    <div
      role={variant === 'error' ? 'alert' : 'status'}
      className={`flex items-start gap-3 rounded-xl border px-3.5 py-3 text-sm ${config.box} ${className}`}
    >
      <div className="mt-0.5">{config.icon}</div>
      <div className="min-w-0 flex-1">
        {title && <p className="font-semibold">{title}</p>}
        <div className={title ? 'mt-0.5 text-xs leading-relaxed opacity-95' : 'text-xs leading-relaxed'}>
          {children}
        </div>
      </div>
    </div>
  );
}
