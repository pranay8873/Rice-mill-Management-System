import { Calendar, Download, Printer, RefreshCw } from 'lucide-react';
import {
  formatReportRangeLabel,
  type DatePresetKey,
  type ReportDateRange,
} from '../../types/reports';
import { Button } from '../ui/Button';
import { Card } from '../ui/Card';

interface ReportDateFilterBarProps {
  preset: DatePresetKey;
  dateRange: ReportDateRange;
  draftStart: string;
  draftEnd: string;
  dateError: string | null;
  loading: boolean;
  onPresetChange: (preset: DatePresetKey) => void;
  onDraftStartChange: (value: string) => void;
  onDraftEndChange: (value: string) => void;
  onApplyCustom: () => void;
  onRefresh: () => void;
  onPrint: () => void;
}

const PRESET_OPTIONS: { key: DatePresetKey; label: string }[] = [
  { key: 'all', label: 'All Time' },
  { key: '7d', label: 'Last 7 Days' },
  { key: '30d', label: 'Last 30 Days' },
  { key: 'month', label: 'This Month' },
  { key: 'quarter', label: 'This Quarter' },
  { key: 'custom', label: 'Custom Range' },
];

export function ReportDateFilterBar({
  preset,
  dateRange,
  draftStart,
  draftEnd,
  dateError,
  loading,
  onPresetChange,
  onDraftStartChange,
  onDraftEndChange,
  onApplyCustom,
  onRefresh,
  onPrint,
}: ReportDateFilterBarProps) {
  return (
    <Card className="print:hidden">
      <div className="space-y-3 p-4 sm:p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          {/* Preset buttons */}
          <div className="flex flex-wrap items-center gap-1.5">
            <span className="mr-1 inline-flex items-center gap-1.5 text-xs font-semibold text-ink-secondary">
              <Calendar className="h-3.5 w-3.5 text-brand" />
              Period:
            </span>
            {PRESET_OPTIONS.map((opt) => {
              const active = preset === opt.key;
              return (
                <button
                  key={opt.key}
                  type="button"
                  onClick={() => onPresetChange(opt.key)}
                  className={`cursor-pointer rounded-lg px-2.5 py-1.5 text-xs font-semibold transition-colors ${
                    active
                      ? 'bg-brand text-white shadow-xs'
                      : 'border border-line bg-surface-subtle text-ink-secondary hover:border-line-strong hover:bg-canvas hover:text-ink'
                  }`}
                >
                  {opt.label}
                </button>
              );
            })}
          </div>

          {/* Actions */}
          <div className="flex flex-wrap items-center gap-2">
            <Button
              variant="outline"
              size="sm"
              onClick={onRefresh}
              isLoading={loading}
              title="Refresh active report data"
            >
              {!loading && <RefreshCw className="h-3.5 w-3.5" />}
              Refresh
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={onPrint}
              title="Open print-friendly report view"
            >
              <Printer className="h-3.5 w-3.5" />
              Print Report
            </Button>
            <span
              title="Server-side CSV, Excel, and PDF export endpoints are not yet available in the backend."
              className="inline-flex h-8.5 cursor-not-allowed items-center gap-1.5 rounded-lg border border-dashed border-line-strong bg-surface-subtle px-3 text-xs font-semibold text-ink-muted"
            >
              <Download className="h-3.5 w-3.5" />
              Export (Unavailable)
            </span>
          </div>
        </div>

        {/* Custom range inputs */}
        {preset === 'custom' && (
          <div className="flex flex-wrap items-end gap-3 rounded-xl border border-line bg-surface-subtle p-3">
            <div>
              <label
                htmlFor="report-start-date"
                className="mb-1 block text-[11px] font-semibold text-ink-secondary uppercase"
              >
                Start Date
              </label>
              <input
                id="report-start-date"
                type="date"
                value={draftStart}
                onChange={(e) => onDraftStartChange(e.target.value)}
                className="h-9 rounded-lg border border-line-strong bg-white px-3 text-xs text-ink focus:border-brand focus:ring-2 focus:ring-brand-ring/20 focus:outline-none"
              />
            </div>
            <div>
              <label
                htmlFor="report-end-date"
                className="mb-1 block text-[11px] font-semibold text-ink-secondary uppercase"
              >
                End Date
              </label>
              <input
                id="report-end-date"
                type="date"
                value={draftEnd}
                onChange={(e) => onDraftEndChange(e.target.value)}
                className="h-9 rounded-lg border border-line-strong bg-white px-3 text-xs text-ink focus:border-brand focus:ring-2 focus:ring-brand-ring/20 focus:outline-none"
              />
            </div>
            <Button size="sm" onClick={onApplyCustom}>
              Apply Range
            </Button>
            {dateError && (
              <p role="alert" className="text-xs font-medium text-danger">
                {dateError}
              </p>
            )}
          </div>
        )}

        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line pt-2.5 text-[11px] text-ink-muted">
          <span>
            Active filter:{' '}
            <strong className="font-semibold text-ink-secondary">
              {formatReportRangeLabel(dateRange)}
            </strong>
          </span>
          <span>
            Backend CSV / PDF / Excel export APIs are not implemented; browser Print is supported.
          </span>
        </div>
      </div>
    </Card>
  );
}
