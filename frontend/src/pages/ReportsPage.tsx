import { useCallback, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  BarChart3,
  BookOpen,
  Boxes,
  Cog,
  ShoppingCart,
  Tractor,
  Wheat,
  type LucideIcon,
} from 'lucide-react';
import { ReportDateFilterBar } from '../components/reports/ReportDateFilterBar';
import { AccountingReportsSection } from '../components/reports/sections/AccountingReportsSection';
import { FarmerReportsSection } from '../components/reports/sections/FarmerReportsSection';
import { InventoryReportsSection } from '../components/reports/sections/InventoryReportsSection';
import { MillingReportsSection } from '../components/reports/sections/MillingReportsSection';
import { ProcurementReportsSection } from '../components/reports/sections/ProcurementReportsSection';
import { SalesReportsSection } from '../components/reports/sections/SalesReportsSection';
import { Badge } from '../components/ui/Badge';
import { useAuth } from '../context/AuthContext';
import { formatDateTime } from '../lib/format';
import {
  computeDatePreset,
  formatReportRangeLabel,
  type DatePresetKey,
  type ReportCategoryId,
  type ReportDateRange,
} from '../types/reports';

interface CategoryConfig {
  id: ReportCategoryId;
  label: string;
  description: string;
  icon: LucideIcon;
  badgeText?: string;
  badgeVariant?: 'warning' | 'brand' | 'neutral';
  restrictedToFinance?: boolean;
}

const REPORT_CATEGORIES: CategoryConfig[] = [
  {
    id: 'procurement',
    label: 'Procurement',
    description: 'Paddy inward totals, farmer date-range report, and pending procurement dues.',
    icon: Wheat,
  },
  {
    id: 'inventory',
    label: 'Inventory',
    description: 'Current stock snapshot, low-stock alerts, cost valuation, and item movement logs.',
    icon: Boxes,
  },
  {
    id: 'milling',
    label: 'Milling',
    description: 'Batch-wise production, output yield, recovery percentage, by-products, and wastage.',
    icon: Cog,
  },
  {
    id: 'sales',
    label: 'Sales',
    description: 'Sales order summary, collections, outstanding customer payments, and payment statuses.',
    icon: ShoppingCart,
  },
  {
    id: 'accounting',
    label: 'Accounting',
    description: 'Provisional P&L, Trial Balance, Cash Flow, Account Balance, and Journal Entry reports.',
    icon: BookOpen,
    badgeText: 'Provisional',
    badgeVariant: 'warning',
    restrictedToFinance: true,
  },
  {
    id: 'farmers',
    label: 'Farmers',
    description: 'Individual farmer procurement history, payment summary, and mill-wide payables.',
    icon: Tractor,
  },
];

function parseCategory(raw: string | null): ReportCategoryId {
  const valid: ReportCategoryId[] = [
    'procurement',
    'inventory',
    'milling',
    'sales',
    'accounting',
    'farmers',
  ];
  return valid.includes(raw as ReportCategoryId) ? (raw as ReportCategoryId) : 'procurement';
}

export default function ReportsPage() {
  const { hasAnyRole, user } = useAuth();
  const canViewAccounting = hasAnyRole(['ADMIN', 'MANAGER', 'ACCOUNTANT']);
  const [searchParams, setSearchParams] = useSearchParams();

  const activeCategory = parseCategory(searchParams.get('category'));
  const activeConfig =
    REPORT_CATEGORIES.find((c) => c.id === activeCategory) ?? REPORT_CATEGORIES[0];

  const [preset, setPreset] = useState<DatePresetKey>('30d');
  const [dateRange, setDateRange] = useState<ReportDateRange>(() => computeDatePreset('30d'));
  const [draftStart, setDraftStart] = useState<string>(() => computeDatePreset('30d').startDate ?? '');
  const [draftEnd, setDraftEnd] = useState<string>(() => computeDatePreset('30d').endDate ?? '');
  const [dateError, setDateError] = useState<string | null>(null);
  const [refreshTick, setRefreshTick] = useState(0);
  const [sectionLoading, setSectionLoading] = useState(false);

  const visibleCategories = REPORT_CATEGORIES.filter(
    (cat) => !cat.restrictedToFinance || canViewAccounting,
  );

  function handleSelectCategory(id: ReportCategoryId) {
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.set('category', id);
      return next;
    });
  }

  function handlePresetChange(nextPreset: DatePresetKey) {
    setDateError(null);
    setPreset(nextPreset);
    if (nextPreset === 'custom') {
      setDraftStart(dateRange.startDate ?? '');
      setDraftEnd(dateRange.endDate ?? '');
      return;
    }
    const nextRange = computeDatePreset(nextPreset);
    setDateRange(nextRange);
    setDraftStart(nextRange.startDate ?? '');
    setDraftEnd(nextRange.endDate ?? '');
  }

  function handleApplyCustomRange() {
    if (draftStart && draftEnd && draftStart > draftEnd) {
      setDateError('Start date cannot be after end date.');
      return;
    }
    if ((draftStart && !draftEnd) || (!draftStart && draftEnd)) {
      setDateError('Please provide both start and end dates, or choose All Time.');
      return;
    }
    setDateError(null);
    setDateRange(
      draftStart && draftEnd ? { startDate: draftStart, endDate: draftEnd } : {},
    );
  }

  const handleRefresh = useCallback(() => {
    setRefreshTick((t) => t + 1);
  }, []);

  const handlePrint = useCallback(() => {
    window.print();
  }, []);

  return (
    <div className="animate-fade-in space-y-6">
      {/* Screen Header */}
      <div className="flex flex-wrap items-end justify-between gap-4 print:hidden">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <Badge variant="brand">
              <BarChart3 className="h-3 w-3" />
              Reports Module
            </Badge>
            <span className="font-mono text-[11px] text-ink-muted">/api/v1/reports</span>
          </div>
          <h1 className="mt-2 text-2xl font-bold tracking-tight text-ink">
            Reports &amp; Analytics
          </h1>
          <p className="mt-1 max-w-3xl text-sm text-ink-secondary">
            Operational and provisional financial reporting powered strictly by existing RiceMill
            ERP backend endpoints. Missing APIs are clearly marked as integration placeholders.
          </p>
        </div>
      </div>

      {/* Print-Only Formal Header */}
      <div className="hidden border-b-2 border-ink pb-3 print:block">
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="text-xs font-bold tracking-widest text-ink-muted uppercase">
              RiceMill ERP — Printable Report
            </p>
            <h1 className="mt-1 text-xl font-bold text-ink">
              {activeConfig.label} Reports
            </h1>
            <p className="mt-0.5 text-xs text-ink-secondary">{activeConfig.description}</p>
          </div>
          <div className="text-right text-[11px] text-ink-secondary">
            <p>
              <strong>Period:</strong> {formatReportRangeLabel(dateRange)}
            </p>
            <p>
              <strong>Printed:</strong> {formatDateTime(new Date().toISOString())}
            </p>
            {user?.fullName && (
              <p>
                <strong>Generated by:</strong> {user.fullName}
              </p>
            )}
          </div>
        </div>
      </div>

      {/* Category Navigation */}
      <nav
        aria-label="Report categories"
        className="flex flex-wrap gap-2 rounded-2xl border border-line bg-white p-2 shadow-[var(--shadow-card)] print:hidden"
      >
        {visibleCategories.map((cat) => {
          const Icon = cat.icon;
          const isActive = cat.id === activeCategory;
          return (
            <button
              key={cat.id}
              type="button"
              onClick={() => handleSelectCategory(cat.id)}
              aria-current={isActive ? 'page' : undefined}
              className={`inline-flex cursor-pointer items-center gap-2 rounded-xl px-3.5 py-2 text-xs font-semibold transition-all sm:text-[13px] ${
                isActive
                  ? 'bg-brand text-white shadow-xs'
                  : 'text-ink-secondary hover:bg-canvas hover:text-ink'
              }`}
            >
              <Icon className="h-4 w-4 shrink-0" />
              <span>{cat.label}</span>
              {cat.badgeText && (
                <span
                  className={`rounded-full px-1.5 py-0.5 text-[9px] font-bold tracking-wider uppercase ${
                    isActive
                      ? 'bg-amber-300/25 text-amber-100'
                      : 'border border-amber-200 bg-warning-soft text-warning'
                  }`}
                >
                  {cat.badgeText}
                </span>
              )}
            </button>
          );
        })}
      </nav>

      {/* Date Range & Action Filter Bar */}
      <ReportDateFilterBar
        preset={preset}
        dateRange={dateRange}
        draftStart={draftStart}
        draftEnd={draftEnd}
        dateError={dateError}
        loading={sectionLoading}
        onPresetChange={handlePresetChange}
        onDraftStartChange={setDraftStart}
        onDraftEndChange={setDraftEnd}
        onApplyCustom={handleApplyCustomRange}
        onRefresh={handleRefresh}
        onPrint={handlePrint}
      />

      {/* Category Subtitle Banner */}
      <div className="flex items-center gap-2.5 px-1 print:hidden">
        <activeConfig.icon className="h-4.5 w-4.5 text-brand" />
        <div>
          <h2 className="text-base font-bold tracking-tight text-ink">
            {activeConfig.label} Reports
          </h2>
          <p className="text-xs text-ink-muted">{activeConfig.description}</p>
        </div>
      </div>

      {/* Active Category Report Section */}
      <div className="min-w-0">
        {activeCategory === 'procurement' && (
          <ProcurementReportsSection
            dateRange={dateRange}
            refreshTick={refreshTick}
            onLoadingChange={setSectionLoading}
          />
        )}
        {activeCategory === 'inventory' && (
          <InventoryReportsSection
            dateRange={dateRange}
            refreshTick={refreshTick}
            onLoadingChange={setSectionLoading}
          />
        )}
        {activeCategory === 'milling' && (
          <MillingReportsSection
            dateRange={dateRange}
            refreshTick={refreshTick}
            onLoadingChange={setSectionLoading}
          />
        )}
        {activeCategory === 'sales' && (
          <SalesReportsSection
            dateRange={dateRange}
            refreshTick={refreshTick}
            onLoadingChange={setSectionLoading}
          />
        )}
        {activeCategory === 'accounting' && (
          <AccountingReportsSection
            dateRange={dateRange}
            refreshTick={refreshTick}
            onLoadingChange={setSectionLoading}
          />
        )}
        {activeCategory === 'farmers' && (
          <FarmerReportsSection
            dateRange={dateRange}
            refreshTick={refreshTick}
            onLoadingChange={setSectionLoading}
          />
        )}
      </div>
    </div>
  );
}
