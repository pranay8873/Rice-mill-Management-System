import { useCallback, useEffect, useRef, useState } from 'react';
import axios from 'axios';
import {
  ArrowDownLeft,
  ArrowUpRight,
  BookOpen,
  Landmark,
  ShieldAlert,
  TrendingDown,
  TrendingUp,
  Wallet,
} from 'lucide-react';
import {
  getAccountBalanceReportNullSafe,
  getAccountsPayableReportNullSafe,
  getAccountsReceivableReportNullSafe,
  getCashFlowReportNullSafe,
  getJournalEntryReportNullSafe,
  getProfitLossReportNullSafe,
  getTrialBalanceReportNullSafe,
} from '../../../api/reportsApi';
import { AccountTypeBadge, JournalStatusBadge } from '../../accounting/AccountingBadges';
import { Alert } from '../../ui/Alert';
import { Badge } from '../../ui/Badge';
import { Card, CardBody, CardHeader } from '../../ui/Card';
import { ErrorState } from '../../ui/States';
import { useAuth } from '../../../context/AuthContext';
import { normalizeApiError } from '../../../lib/errors';
import { formatCurrency, formatDateTime } from '../../../lib/format';
import type { AccountType } from '../../../types/accounting';
import type {
  AccountBalanceReportRow,
  JournalEntryReportRow,
  ProfitLossReportDTO,
  ReportDateRange,
  TrialBalanceReportRow,
} from '../../../types/reports';
import { HorizontalBarChart } from '../ReportCharts';
import { ProvisionalBanner } from '../ProvisionalBanner';
import { ReportDataTable, type ReportColumn } from '../ReportDataTable';
import { ReportPlaceholderCard } from '../ReportPlaceholderCard';
import { ReportSummaryCard } from '../ReportSummaryCard';

interface AccountingReportsSectionProps {
  dateRange: ReportDateRange;
  refreshTick: number;
  onLoadingChange?: (loading: boolean) => void;
}

const VALID_ACCOUNT_TYPES = new Set<string>(['ASSET', 'LIABILITY', 'EQUITY', 'INCOME', 'EXPENSE']);

export function AccountingReportsSection({
  dateRange,
  refreshTick,
  onLoadingChange,
}: AccountingReportsSectionProps) {
  const { hasAnyRole } = useAuth();
  const canViewAccounting = hasAnyRole(['ADMIN', 'MANAGER', 'ACCOUNTANT']);

  const [pl, setPl] = useState<ProfitLossReportDTO | null>(null);
  const [plLoading, setPlLoading] = useState(true);
  const [plError, setPlError] = useState<string | null>(null);

  const [cashFlow, setCashFlow] = useState<number | null>(null);
  const [cfLoading, setCfLoading] = useState(true);
  const [cfError, setCfError] = useState<string | null>(null);

  const [receivables, setReceivables] = useState<number | null>(null);
  const [arLoading, setArLoading] = useState(true);
  const [arError, setArError] = useState<string | null>(null);

  const [payables, setPayables] = useState<number | null>(null);
  const [apLoading, setApLoading] = useState(true);
  const [apError, setApError] = useState<string | null>(null);

  const [trialBalance, setTrialBalance] = useState<TrialBalanceReportRow[]>([]);
  const [tbLoading, setTbLoading] = useState(true);
  const [tbError, setTbError] = useState<string | null>(null);

  const [accountBalances, setAccountBalances] = useState<AccountBalanceReportRow[]>([]);
  const [abLoading, setAbLoading] = useState(true);
  const [abError, setAbError] = useState<string | null>(null);

  const [journalRows, setJournalRows] = useState<JournalEntryReportRow[]>([]);
  const [jeLoading, setJeLoading] = useState(true);
  const [jeError, setJeError] = useState<string | null>(null);

  const abortRef = useRef<AbortController | null>(null);

  const loadData = useCallback(async () => {
    if (!canViewAccounting) return;

    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    const { signal } = controller;

    setPlLoading(true);
    setPlError(null);
    setCfLoading(true);
    setCfError(null);
    setArLoading(true);
    setArError(null);
    setApLoading(true);
    setApError(null);
    setTbLoading(true);
    setTbError(null);
    setAbLoading(true);
    setAbError(null);
    setJeLoading(true);
    setJeError(null);

    await Promise.allSettled([
      getProfitLossReportNullSafe(dateRange, signal)
        .then((d) => {
          if (!signal.aborted) {
            setPl(d);
            setPlLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setPl(null);
          setPlError(normalizeApiError(err).message);
          setPlLoading(false);
        }),

      getCashFlowReportNullSafe(dateRange, signal)
        .then((d) => {
          if (!signal.aborted) {
            setCashFlow(d);
            setCfLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setCashFlow(null);
          setCfError(normalizeApiError(err).message);
          setCfLoading(false);
        }),

      getAccountsReceivableReportNullSafe(signal)
        .then((d) => {
          if (!signal.aborted) {
            setReceivables(d);
            setArLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setReceivables(null);
          setArError(normalizeApiError(err).message);
          setArLoading(false);
        }),

      getAccountsPayableReportNullSafe(signal)
        .then((d) => {
          if (!signal.aborted) {
            setPayables(d);
            setApLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setPayables(null);
          setApError(normalizeApiError(err).message);
          setApLoading(false);
        }),

      getTrialBalanceReportNullSafe(dateRange, signal)
        .then((d) => {
          if (!signal.aborted) {
            setTrialBalance(d);
            setTbLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setTrialBalance([]);
          setTbError(normalizeApiError(err).message);
          setTbLoading(false);
        }),

      getAccountBalanceReportNullSafe(signal)
        .then((d) => {
          if (!signal.aborted) {
            setAccountBalances(d);
            setAbLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setAccountBalances([]);
          setAbError(normalizeApiError(err).message);
          setAbLoading(false);
        }),

      getJournalEntryReportNullSafe(dateRange, signal)
        .then((d) => {
          if (!signal.aborted) {
            setJournalRows(d);
            setJeLoading(false);
          }
        })
        .catch((err) => {
          if (axios.isCancel(err) || signal.aborted) return;
          setJournalRows([]);
          setJeError(normalizeApiError(err).message);
          setJeLoading(false);
        }),
    ]);
  }, [canViewAccounting, dateRange]);

  useEffect(() => {
    if (canViewAccounting) {
      void loadData();
    } else {
      onLoadingChange?.(false);
    }
    return () => abortRef.current?.abort();
  }, [canViewAccounting, loadData, refreshTick, onLoadingChange]);

  useEffect(() => {
    if (canViewAccounting) {
      onLoadingChange?.(
        plLoading || cfLoading || arLoading || apLoading || tbLoading || abLoading || jeLoading,
      );
    }
  }, [
    canViewAccounting,
    plLoading,
    cfLoading,
    arLoading,
    apLoading,
    tbLoading,
    abLoading,
    jeLoading,
    onLoadingChange,
  ]);

  if (!canViewAccounting) {
    return (
      <Card>
        <CardBody className="flex flex-col items-center justify-center py-12 text-center">
          <div className="flex h-12 w-12 items-center justify-center rounded-xl border border-amber-200 bg-warning-soft text-warning">
            <ShieldAlert className="h-6 w-6" />
          </div>
          <h3 className="mt-3 text-base font-semibold text-ink">Restricted Financial Reports</h3>
          <p className="mt-1 max-w-md text-xs leading-relaxed text-ink-secondary">
            In line with RiceMill ERP accounting access controls, Profit &amp; Loss, Trial Balance,
            Cash Flow, and Account Balance reports are visible only to{' '}
            <strong>ADMIN</strong>, <strong>MANAGER</strong>, and <strong>ACCOUNTANT</strong> roles.
          </p>
        </CardBody>
      </Card>
    );
  }

  const trialBalanceColumns: ReportColumn<TrialBalanceReportRow>[] = [
    {
      key: 'code',
      header: 'Account Code',
      sortValue: (r) => r.accountCode,
      render: (r) => <span className="font-mono text-[11px] font-semibold">{r.accountCode ?? '—'}</span>,
    },
    {
      key: 'name',
      header: 'Account Name',
      sortValue: (r) => r.accountName,
      render: (r) => <span className="font-medium text-ink">{r.accountName ?? '—'}</span>,
    },
    {
      key: 'type',
      header: 'Type',
      align: 'center',
      sortValue: (r) => r.accountType,
      render: (r) =>
        r.accountType && VALID_ACCOUNT_TYPES.has(r.accountType) ? (
          <AccountTypeBadge type={r.accountType as AccountType} />
        ) : (
          <span className="text-ink-muted">{r.accountType ?? '—'}</span>
        ),
    },
    {
      key: 'debit',
      header: 'Debit',
      align: 'right',
      sortValue: (r) => r.debit,
      render: (r) => (
        <span className="tabular-nums">
          {r.debit === null ? '—' : r.debit > 0 ? formatCurrency(r.debit) : '—'}
        </span>
      ),
    },
    {
      key: 'credit',
      header: 'Credit',
      align: 'right',
      sortValue: (r) => r.credit,
      render: (r) => (
        <span className="tabular-nums">
          {r.credit === null ? '—' : r.credit > 0 ? formatCurrency(r.credit) : '—'}
        </span>
      ),
    },
    {
      key: 'signed',
      header: 'Net Signed (Dr − Cr)',
      align: 'right',
      sortValue: (r) => r.signedBalance,
      render: (r) => (
        <span className="tabular-nums font-semibold">{formatCurrency(r.signedBalance)}</span>
      ),
    },
  ];

  const accountBalanceColumns: ReportColumn<AccountBalanceReportRow>[] = [
    {
      key: 'code',
      header: 'Account Code',
      sortValue: (r) => r.accountCode,
      render: (r) => <span className="font-mono text-[11px] font-semibold">{r.accountCode ?? '—'}</span>,
    },
    {
      key: 'name',
      header: 'Account Name',
      sortValue: (r) => r.accountName,
      render: (r) => <span className="font-medium text-ink">{r.accountName ?? '—'}</span>,
    },
    {
      key: 'type',
      header: 'Type',
      align: 'center',
      sortValue: (r) => r.accountType,
      render: (r) =>
        r.accountType && VALID_ACCOUNT_TYPES.has(r.accountType) ? (
          <AccountTypeBadge type={r.accountType as AccountType} />
        ) : (
          <span className="text-ink-muted">{r.accountType ?? '—'}</span>
        ),
    },
    {
      key: 'balance',
      header: 'Current Balance',
      align: 'right',
      sortValue: (r) => r.currentBalance,
      render: (r) => (
        <span className="tabular-nums font-semibold">{formatCurrency(r.currentBalance)}</span>
      ),
    },
  ];

  const journalColumns: ReportColumn<JournalEntryReportRow>[] = [
    {
      key: 'journalNumber',
      header: 'Journal #',
      sortValue: (r) => r.journalNumber,
      render: (r) => (
        <span className="font-mono text-[11px] font-semibold text-ink">{r.journalNumber ?? '—'}</span>
      ),
    },
    {
      key: 'date',
      header: 'Date',
      sortValue: (r) => r.transactionDate,
      render: (r) => <span className="whitespace-nowrap">{formatDateTime(r.transactionDate)}</span>,
    },
    {
      key: 'desc',
      header: 'Description',
      sortValue: (r) => r.description,
      render: (r) => (
        <span className="line-clamp-2 max-w-xs text-ink-secondary">{r.description ?? '—'}</span>
      ),
    },
    {
      key: 'status',
      header: 'Status',
      align: 'center',
      sortValue: (r) => r.status,
      render: (r) => (r.status ? <JournalStatusBadge status={r.status} /> : '—'),
    },
    {
      key: 'reversed',
      header: 'State',
      align: 'center',
      sortValue: (r) => r.reversedFlag,
      render: (r) =>
        r.reversedFlag === 'REVERSED' ? (
          <Badge variant="danger">Reversed</Badge>
        ) : (
          <Badge variant="success">{r.reversedFlag ?? '—'}</Badge>
        ),
    },
    {
      key: 'ref',
      header: 'Reference',
      sortValue: (r) => r.referenceType,
      render: (r) => (
        <span className="text-[11px] text-ink-muted">
          {r.referenceType ?? '—'}
          {r.referenceId !== null ? ` #${r.referenceId}` : ''}
        </span>
      ),
    },
  ];

  return (
    <div className="space-y-6">
      <ProvisionalBanner />

      {/* Top Financial KPI Summary (all backend-calculated, provisional) */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <ReportSummaryCard
          label="Total Income"
          value={plError ? 'Error' : formatCurrency(pl?.totalIncome)}
          subtext={plError ?? 'Posted journal entries (P&L)'}
          icon={TrendingUp}
          accent="success"
          loading={plLoading}
          provisional
        />
        <ReportSummaryCard
          label="Total Expenses"
          value={plError ? 'Error' : formatCurrency(pl?.totalExpenses)}
          subtext={plError ?? 'Posted journal entries (P&L)'}
          icon={TrendingDown}
          accent="danger"
          loading={plLoading}
          provisional
        />
        <ReportSummaryCard
          label="Net Profit"
          value={plError ? 'Error' : formatCurrency(pl?.netProfit)}
          subtext={plError ?? 'Backend ProfitLossDTO.netProfit'}
          icon={Wallet}
          accent="brand"
          loading={plLoading}
          provisional
        />
        <ReportSummaryCard
          label="Net Cash Flow"
          value={cfError ? 'Error' : formatCurrency(cashFlow)}
          subtext={cfError ?? 'CASH & BANK_TRANSFER transactions only'}
          icon={Landmark}
          accent="info"
          loading={cfLoading}
          provisional
        />
      </div>

      {/* AR / AP Subledger Totals */}
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
        <ReportSummaryCard
          label="Accounts Receivable (Subledger)"
          value={arError ? 'Error' : formatCurrency(receivables)}
          subtext={arError ?? 'GET /api/v1/reports/accounting/receivables'}
          icon={ArrowDownLeft}
          accent="info"
          loading={arLoading}
          provisional
        />
        <ReportSummaryCard
          label="Accounts Payable (Subledger)"
          value={apError ? 'Error' : formatCurrency(payables)}
          subtext={apError ?? 'GET /api/v1/reports/accounting/payables'}
          icon={ArrowUpRight}
          accent="warning"
          loading={apLoading}
          provisional
        />
      </div>

      {/* Profit & Loss Statement Card */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Profit & Loss Statement (Provisional)"
          subtitle="Source: GET /api/v1/reports/accounting/profit-loss — posted journal entries"
          action={<Badge variant="warning">Provisional</Badge>}
        />
        <CardBody>
          {plError ? (
            <ErrorState message={plError} onRetry={loadData} />
          ) : (
            <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
              <div className="divide-y divide-line text-sm">
                <div className="flex items-center justify-between py-2.5">
                  <span className="text-ink-secondary">Total Income</span>
                  <span className="tabular-nums font-semibold text-success">
                    {plLoading ? '…' : formatCurrency(pl?.totalIncome)}
                  </span>
                </div>
                <div className="flex items-center justify-between py-2.5">
                  <span className="text-ink-secondary">Gross Profit (backend)</span>
                  <span className="tabular-nums font-medium text-ink">
                    {plLoading ? '…' : formatCurrency(pl?.grossProfit)}
                  </span>
                </div>
                <div className="flex items-center justify-between py-2.5">
                  <span className="text-ink-secondary">Operating Income (backend)</span>
                  <span className="tabular-nums font-medium text-ink">
                    {plLoading ? '…' : formatCurrency(pl?.operatingIncome)}
                  </span>
                </div>
                <div className="flex items-center justify-between py-2.5">
                  <span className="text-ink-secondary">Total Expenses</span>
                  <span className="tabular-nums font-semibold text-danger">
                    {plLoading ? '…' : formatCurrency(pl?.totalExpenses)}
                  </span>
                </div>
                <div className="flex items-center justify-between py-2.5">
                  <span className="text-ink-secondary">Operating Expenses (backend)</span>
                  <span className="tabular-nums font-medium text-ink">
                    {plLoading ? '…' : formatCurrency(pl?.operatingExpenses)}
                  </span>
                </div>
                <div className="flex items-center justify-between border-t-2 border-line pt-3 text-base">
                  <span className="font-bold text-ink">Net Profit</span>
                  <span className="tabular-nums font-bold text-brand">
                    {plLoading ? '…' : formatCurrency(pl?.netProfit)}
                  </span>
                </div>
              </div>

              <div className="space-y-4">
                <HorizontalBarChart
                  data={[
                    { label: 'Total Income', value: pl?.totalIncome ?? null, color: '#166534' },
                    { label: 'Total Expenses', value: pl?.totalExpenses ?? null, color: '#991b1b' },
                    { label: 'Net Profit', value: pl?.netProfit ?? null, color: '#154c3b' },
                  ]}
                  valueFormatter={(v) => formatCurrency(v)}
                />
                <Alert variant="info" title="Backend P&L note">
                  Current backend logic sets <code>grossProfit</code> and{' '}
                  <code>operatingIncome</code> equal to <code>totalIncome</code> without a separate
                  COGS deduction.
                </Alert>
              </div>
            </div>
          )}
        </CardBody>
      </Card>

      {/* Cash Flow Caveat */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Cash Flow Summary (Provisional)"
          subtitle="Source: GET /api/v1/reports/accounting/cash-flow"
          action={<Badge variant="warning">Provisional</Badge>}
        />
        <CardBody className="space-y-3">
          {cfError ? (
            <ErrorState message={cfError} onRetry={loadData} />
          ) : (
            <div className="flex flex-wrap items-center justify-between gap-4 rounded-xl border border-line bg-surface-subtle p-4">
              <div>
                <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                  Net Cash Flow (Selected Period)
                </p>
                <p className="tabular-nums mt-1 text-2xl font-bold text-ink">
                  {cfLoading ? '…' : formatCurrency(cashFlow)}
                </p>
              </div>
              <BookOpen className="h-6 w-6 text-info" />
            </div>
          )}
          <Alert variant="warning" title="Known backend cash flow limitations">
            This endpoint returns a single net figure only (no operating/investing/financing or
            inflow/outflow breakdown). It counts only <code>CASH</code> and{' '}
            <code>BANK_TRANSFER</code> FinancialTransactions and excludes <code>TRANSFER</code> and{' '}
            <code>ADJUSTMENT</code> records.
          </Alert>
        </CardBody>
      </Card>

      {/* Trial Balance */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Trial Balance (Provisional)"
          subtitle="Source: GET /api/v1/reports/accounting/trial-balance — derived from posted journal entries"
          action={<Badge variant="warning">Provisional</Badge>}
        />
        <div className="border-b border-line px-5 py-3">
          <Alert variant="info" title="Opening balance & date-filter caveat">
            The backend Trial Balance adds full account opening balances even when a date range is
            supplied. No frontend total recalculation is performed; values come directly from the
            server tuple <code>[accountCode, accountName, accountType, balance]</code>.
          </Alert>
        </div>
        <ReportDataTable
          rows={trialBalance}
          columns={trialBalanceColumns}
          rowKey={(r, i) => `${r.accountCode ?? 'tb'}-${i}`}
          loading={tbLoading}
          error={tbError}
          onRetry={loadData}
          emptyTitle="No trial balance rows"
          emptyDescription="No active accounts were returned by the trial balance endpoint."
          searchPlaceholder="Search account code, name, or type…"
          searchPredicate={(r, q) =>
            (r.accountCode ?? '').toLowerCase().includes(q) ||
            (r.accountName ?? '').toLowerCase().includes(q) ||
            (r.accountType ?? '').toLowerCase().includes(q)
          }
          defaultSortKey="code"
          initialPageSize={25}
        />
      </Card>

      {/* Missing API Placeholder: Formal Balance Sheet */}
      <ReportPlaceholderCard
        title="Formal Balance Sheet Statement"
        description="Structured Assets = Liabilities + Equity financial position statement with reconciliation checks and retained earnings."
        missingEndpoint="GET /api/v1/reports/accounting/balance-sheet?asOfDate"
        reason="No Balance Sheet endpoint exists in AccountingReportController. The Account Balance Report below lists raw current account balances only."
      />

      {/* Account Balance Report */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Account Balance Report (Provisional)"
          subtitle="Source: GET /api/v1/reports/accounting/account-balance (current snapshot — not date filtered)"
          action={<Badge variant="warning">Provisional</Badge>}
        />
        <ReportDataTable
          rows={accountBalances}
          columns={accountBalanceColumns}
          rowKey={(r, i) => `${r.accountCode ?? 'ab'}-${i}`}
          loading={abLoading}
          error={abError}
          onRetry={loadData}
          emptyTitle="No account balances found"
          emptyDescription="No active accounts were returned by the backend."
          searchPlaceholder="Search account code, name, or type…"
          searchPredicate={(r, q) =>
            (r.accountCode ?? '').toLowerCase().includes(q) ||
            (r.accountName ?? '').toLowerCase().includes(q) ||
            (r.accountType ?? '').toLowerCase().includes(q)
          }
          defaultSortKey="code"
          initialPageSize={25}
        />
      </Card>

      {/* Journal Entry Report */}
      <Card className="print:break-inside-avoid print:shadow-none">
        <CardHeader
          title="Journal Entry Audit Report (Provisional)"
          subtitle="Source: GET /api/v1/reports/accounting/journal-entry"
          action={<Badge variant="warning">Provisional</Badge>}
        />
        <ReportDataTable
          rows={journalRows}
          columns={journalColumns}
          rowKey={(r, i) => `${r.journalNumber ?? 'je'}-${i}`}
          loading={jeLoading}
          error={jeError}
          onRetry={loadData}
          emptyTitle="No journal entries found"
          emptyDescription="No journal entries matched the selected date range."
          searchPlaceholder="Search journal #, description, or status…"
          searchPredicate={(r, q) =>
            (r.journalNumber ?? '').toLowerCase().includes(q) ||
            (r.description ?? '').toLowerCase().includes(q) ||
            (r.status ?? '').toLowerCase().includes(q) ||
            (r.referenceType ?? '').toLowerCase().includes(q)
          }
          defaultSortKey="date"
          defaultSortDir="desc"
        />
      </Card>
    </div>
  );
}
