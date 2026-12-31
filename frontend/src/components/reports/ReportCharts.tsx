import { BarChart3 } from 'lucide-react';
import { EmptyState } from '../ui/States';

export interface BarDatum {
  label: string;
  value: number | null;
  color: string;
  sublabel?: string;
}

interface HorizontalBarChartProps {
  data: BarDatum[];
  valueFormatter: (value: number) => string;
  emptyTitle?: string;
  emptyDescription?: string;
}

/**
 * Zero-dependency accessible horizontal bar chart using crisp HTML/CSS bars.
 * Preserves null values as "—" without inventing zeros.
 */
export function HorizontalBarChart({
  data,
  valueFormatter,
  emptyTitle = 'No chart data available',
  emptyDescription = 'No numeric figures were returned for this selection.',
}: HorizontalBarChartProps) {
  const numericValues = data
    .map((d) => d.value)
    .filter((v): v is number => v !== null && Number.isFinite(v));

  if (data.length === 0 || numericValues.length === 0) {
    return (
      <EmptyState
        icon={BarChart3}
        title={emptyTitle}
        description={emptyDescription}
      />
    );
  }

  const maxAbs = Math.max(...numericValues.map((v) => Math.abs(v)), 0);
  const hasNegative = numericValues.some((v) => v < 0);

  return (
    <div className="space-y-3.5" role="list">
      {data.map((item) => {
        const hasValue = item.value !== null && Number.isFinite(item.value);
        const rawValue = hasValue ? (item.value as number) : 0;
        const isNegative = hasValue && rawValue < 0;
        const absValue = Math.abs(rawValue);
        const pct = maxAbs > 0 ? Math.max((absValue / maxAbs) * 100, absValue > 0 ? 1.5 : 0) : 0;
        const halfPct = pct / 2;
        const displayValue = hasValue ? valueFormatter(rawValue) : '—';
        const barColor = isNegative ? '#991b1b' : item.color;

        return (
          <div key={item.label} className="space-y-1.5" role="listitem">
            <div className="flex items-baseline justify-between gap-3 text-xs">
              <div className="min-w-0">
                <span className="font-semibold text-ink">{item.label}</span>
                {item.sublabel && (
                  <span className="ml-2 text-[11px] text-ink-muted">{item.sublabel}</span>
                )}
              </div>
              <span
                className={`tabular-nums shrink-0 font-semibold ${
                  isNegative ? 'text-danger' : 'text-ink'
                }`}
              >
                {displayValue}
              </span>
            </div>
            {hasNegative ? (
              <div
                className="relative h-3 w-full overflow-hidden rounded-full bg-canvas"
                aria-label={`${item.label}: ${displayValue}${isNegative ? ' (negative)' : ''}`}
                title={`${item.label}: ${displayValue}`}
              >
                <div
                  className="absolute inset-y-0 left-1/2 z-10 w-px -translate-x-1/2 bg-line-strong"
                  aria-hidden="true"
                />
                {hasValue && absValue > 0 && (
                  <div
                    className={`absolute inset-y-0 transition-all duration-300 ${
                      isNegative ? 'rounded-l-full' : 'rounded-r-full'
                    }`}
                    style={
                      isNegative
                        ? {
                            right: '50%',
                            width: `${Math.max(halfPct, 0.75)}%`,
                            backgroundColor: barColor,
                          }
                        : {
                            left: '50%',
                            width: `${Math.max(halfPct, 0.75)}%`,
                            backgroundColor: barColor,
                          }
                    }
                  />
                )}
              </div>
            ) : (
              <div className="h-3 w-full overflow-hidden rounded-full bg-canvas">
                <div
                  className="h-full rounded-full transition-all duration-300"
                  style={{
                    width: hasValue ? `${pct}%` : '0%',
                    backgroundColor: barColor,
                  }}
                  title={`${item.label}: ${displayValue}`}
                />
              </div>
            )}
          </div>
        );
      })}
    </div>
  );
}

export interface SegmentDatum {
  label: string;
  value: number | null;
  color: string;
}

interface SegmentedDistributionBarProps {
  segments: SegmentDatum[];
  valueFormatter: (value: number) => string;
  emptyLabel?: string;
}

/**
 * Displays proportional composition strictly from non-negative backend values.
 * If backend total is missing or zero, shows an honest empty bar instead of fabricating splits.
 */
export function SegmentedDistributionBar({
  segments,
  valueFormatter,
  emptyLabel = 'No positive quantity breakdown available for the selected range.',
}: SegmentedDistributionBarProps) {
  const validPositive = segments.filter(
    (s): s is { label: string; value: number; color: string } =>
      s.value !== null && Number.isFinite(s.value) && s.value > 0,
  );
  const sum = validPositive.reduce((acc, s) => acc + s.value, 0);

  if (sum <= 0) {
    return (
      <div className="rounded-xl border border-dashed border-line-strong bg-surface-subtle px-4 py-5 text-center text-xs text-ink-muted">
        {emptyLabel}
      </div>
    );
  }

  return (
    <div className="space-y-3">
      <div className="flex h-4 w-full overflow-hidden rounded-full bg-canvas">
        {validPositive.map((seg) => {
          const widthPct = (seg.value / sum) * 100;
          return (
            <div
              key={seg.label}
              className="h-full transition-all duration-300 first:rounded-l-full last:rounded-r-full"
              style={{
                width: `${widthPct}%`,
                backgroundColor: seg.color,
              }}
              title={`${seg.label}: ${valueFormatter(seg.value)} (${widthPct.toFixed(1)}%)`}
            />
          );
        })}
      </div>

      <div className="grid grid-cols-2 gap-x-4 gap-y-2 sm:grid-cols-3 lg:grid-cols-5">
        {segments.map((seg) => {
          const pct =
            seg.value !== null && Number.isFinite(seg.value) && seg.value > 0
              ? (seg.value / sum) * 100
              : null;
          return (
            <div key={seg.label} className="flex items-start gap-2">
              <span
                className="mt-1 h-2.5 w-2.5 shrink-0 rounded-full"
                style={{ backgroundColor: seg.color }}
              />
              <div className="min-w-0">
                <p className="truncate text-[11px] font-medium text-ink-secondary">{seg.label}</p>
                <p className="tabular-nums text-xs font-semibold text-ink">
                  {seg.value !== null ? valueFormatter(seg.value) : '—'}
                </p>
                {pct !== null && (
                  <p className="tabular-nums text-[10px] text-ink-muted">{pct.toFixed(1)}% share</p>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
