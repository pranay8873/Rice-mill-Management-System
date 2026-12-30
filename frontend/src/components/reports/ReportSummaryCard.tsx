import type { LucideIcon } from 'lucide-react';
import { Badge } from '../ui/Badge';
import { Card } from '../ui/Card';
import { Skeleton } from '../ui/Feedback';

export type ReportCardAccent = 'brand' | 'grain' | 'info' | 'success' | 'warning' | 'danger';

const accentStyles: Record<ReportCardAccent, string> = {
  brand: 'bg-brand-soft text-brand',
  grain: 'bg-grain-soft text-[#9a6719]',
  info: 'bg-info-soft text-info',
  success: 'bg-success-soft text-success',
  warning: 'bg-warning-soft text-warning',
  danger: 'bg-danger-soft text-danger',
};

interface ReportSummaryCardProps {
  label: string;
  value: string;
  subtext?: string;
  icon: LucideIcon;
  accent?: ReportCardAccent;
  loading?: boolean;
  provisional?: boolean;
  valueClassName?: string;
}

export function ReportSummaryCard({
  label,
  value,
  subtext,
  icon: Icon,
  accent = 'brand',
  loading = false,
  provisional = false,
  valueClassName = '',
}: ReportSummaryCardProps) {
  return (
    <Card className="transition-all duration-150 hover:border-line-strong print:break-inside-avoid print:shadow-none">
      <div className="p-4 sm:p-5">
        <div className="flex items-start justify-between gap-3">
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center gap-1.5">
              <p className="text-[11px] font-semibold tracking-wide text-ink-muted uppercase">
                {label}
              </p>
              {provisional && (
                <Badge variant="warning" className="px-1.5 py-0 text-[9px] uppercase">
                  Provisional
                </Badge>
              )}
            </div>
            {loading ? (
              <Skeleton className="mt-2.5 h-7 w-28" />
            ) : (
              <p
                className={`tabular-nums mt-2 truncate text-xl font-bold tracking-tight text-ink sm:text-2xl ${valueClassName}`}
                title={value}
              >
                {value}
              </p>
            )}
          </div>
          <div
            className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-xl sm:h-10 sm:w-10 ${accentStyles[accent]}`}
          >
            <Icon className="h-4.5 w-4.5 sm:h-5 sm:w-5" />
          </div>
        </div>
        {loading ? (
          <Skeleton className="mt-2.5 h-3.5 w-36" />
        ) : subtext ? (
          <p className="mt-2 text-xs leading-snug text-ink-secondary">{subtext}</p>
        ) : null}
      </div>
    </Card>
  );
}
