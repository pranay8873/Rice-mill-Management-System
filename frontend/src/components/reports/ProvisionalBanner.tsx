import { AlertTriangle } from 'lucide-react';

interface ProvisionalBannerProps {
  title?: string;
  description?: string;
  compact?: boolean;
}

/**
 * Prominent banner marking financial and valuation figures as provisional
 * while the separate backend accounting integrity audit is in progress.
 */
export function ProvisionalBanner({
  title = 'Provisional Financial Data — Audit in Progress',
  description = 'Accounting records are currently undergoing a separate integrity audit and backend reconciliation. Figures displayed below come directly from existing backend endpoints without frontend recalculation and should be treated as provisional until reconciliation is completed.',
  compact = false,
}: ProvisionalBannerProps) {
  return (
    <div
      role="status"
      className={`flex items-start gap-3 rounded-2xl border border-amber-300 bg-warning-soft text-warning print:border-amber-500 ${
        compact ? 'px-3.5 py-2.5' : 'px-4 py-3.5 sm:px-5'
      }`}
    >
      <AlertTriangle className={`shrink-0 text-amber-600 ${compact ? 'mt-0.5 h-4 w-4' : 'mt-0.5 h-5 w-5'}`} />
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-2">
          <p className={`font-semibold text-amber-900 ${compact ? 'text-xs' : 'text-sm'}`}>
            {title}
          </p>
          <span className="rounded-full border border-amber-300 bg-amber-100/80 px-2 py-0.5 text-[10px] font-bold tracking-wider text-amber-900 uppercase">
            Provisional
          </span>
        </div>
        <p className="mt-1 text-xs leading-relaxed text-amber-900/90">{description}</p>
      </div>
    </div>
  );
}
