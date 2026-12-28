import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  ArrowDownLeft,
  ArrowUpRight,
  Banknote,
  BookOpen,
  CheckCircle2,
  CreditCard,
  Eye,
  FileSpreadsheet,
  IndianRupee,
  Landmark,
  Pencil,
  Plus,
  Receipt,
  RefreshCw,
  RotateCcw,
  Search,
  TrendingDown,
  TrendingUp,
  Wallet,
} from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  getAccountBalanceReport,
  getAccountsPayableTotal,
  getAccountsReceivableTotal,
  getAllAccounts,
  getAllExpenses,
  getAllFinancialTransactions,
  getAllJournalEntries,
  getCashFlowSummary,
  getJournalEntryReport,
  getProfitLossReport,
  getTrialBalanceReport,
  postExpense,
  postJournalEntry,
  reverseJournalEntry,
} from '../api/accountingApi';
import { getDashboardAccounting } from '../api/dashboardApi';
import {
  AccountTypeBadge,
  AccountingTxTypeBadge,
  ExpenseCategoryBadge,
  JournalStatusBadge,
  PaymentMethodBadge,
} from '../components/accounting/AccountingBadges';
import { AccountFormModal } from '../components/accounting/AccountFormModal';
import { ExpenseFormModal } from '../components/accounting/ExpenseFormModal';
import {
  FinancialTransactionModal,
  type FinancialEntryMode,
} from '../components/accounting/FinancialTransactionModal';
import { Alert } from '../components/ui/Alert';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { normalizeApiError } from '../lib/errors';
import { formatCount, formatCurrency, formatDateTime } from '../lib/format';
import {
  ACCOUNT_TYPES,
  ACCOUNT_TYPE_LABELS,
  ACCOUNTING_TRANSACTION_TYPES,
  ACCOUNTING_TRANSACTION_TYPE_LABELS,
  EXPENSE_CATEGORIES,
  EXPENSE_CATEGORY_LABELS,
  PAYMENT_METHODS,
  PAYMENT_METHOD_LABELS,
  computeJournalEntryTotals,
  type Account,
  type AccountBalanceRow,
  type AccountType,
  type AccountingTransactionType,
  type Expense,
  type ExpenseCategory,
  type FinancialTransaction,
  type JournalEntry,
  type PaymentMethod,
  type ProfitLossReport,
  type TrialBalanceRow,
} from '../types/accounting';
import type { DashboardAccountingDTO } from '../types/dashboard';

type AccountingTab =
  | 'overview'
  | 'accounts'
  | 'journals'
  | 'expenses'
  | 'transactions'
  | 'statements';
type StatementSubTab =
  | 'trial-balance'
  | 'profit-loss'
  | 'balance-sheet'
  | 'cash-flow'
  | 'ar-ap'
  | 'account-balance';

const selectClasses =
  'h-9.5 rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

function normalizeTab(raw: string | null): AccountingTab {
  if (
    raw === 'accounts' ||
    raw === 'journals' ||
    raw === 'expenses' ||
    raw === 'transactions' ||
    raw === 'statements'
  ) {
    return raw;
  }
  return 'overview';
}

export default function AccountingPage() {
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  // View: ADMIN, ACCOUNTANT, MANAGER · Write: ADMIN, ACCOUNTANT only
  const canWrite = hasAnyRole(['ADMIN', 'ACCOUNTANT']);

  const [searchParams, setSearchParams] = useSearchParams();
  const activeTab = normalizeTab(searchParams.get('tab'));
  const [statementTab, setStatementTab] = useState<StatementSubTab>('trial-balance');

  // Shared date range filter
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const dateInvalid = Boolean(startDate && endDate && startDate > endDate);
  const singleSidedDate = Boolean((startDate && !endDate) || (!startDate && endDate));

  // Core data
  const [dashboard, setDashboard] = useState<DashboardAccountingDTO | null>(null);
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [journals, setJournals] = useState<JournalEntry[]>([]);
  const [reversedMap, setReversedMap] = useState<Record<string, boolean>>({});
  const [expenses, setExpenses] = useState<Expense[]>([]);
  const [transactions, setTransactions] = useState<FinancialTransaction[]>([]);

  // Statement data
  const [profitLoss, setProfitLoss] = useState<ProfitLossReport | null>(null);
  const [cashFlow, setCashFlow] = useState<number | null>(null);
  const [trialBalance, setTrialBalance] = useState<TrialBalanceRow[]>([]);
  const [accountBalanceReport, setAccountBalanceReport] = useState<AccountBalanceRow[]>([]);
  const [arTotal, setArTotal] = useState<number | null>(null);
  const [apTotal, setApTotal] = useState<number | null>(null);

  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Local filters
  const [acctSearch, setAcctSearch] = useState('');
  const debouncedAcctSearch = useDebouncedValue(acctSearch, 200);
  const [acctTypeFilter, setAcctTypeFilter] = useState<'ALL' | AccountType>('ALL');
  const [acctStatusFilter, setAcctStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');

  const [jeSearch, setJeSearch] = useState('');
  const debouncedJeSearch = useDebouncedValue(jeSearch, 200);
  const [jeStatusFilter, setJeStatusFilter] = useState<'ALL' | 'POSTED' | 'DRAFT' | 'REVERSED'>(
    'ALL',
  );

  const [expSearch, setExpSearch] = useState('');
  const debouncedExpSearch = useDebouncedValue(expSearch, 200);
  const [expCatFilter, setExpCatFilter] = useState<'ALL' | ExpenseCategory>('ALL');

  const [txSearch, setTxSearch] = useState('');
  const debouncedTxSearch = useDebouncedValue(txSearch, 200);
  const [txTypeFilter, setTxTypeFilter] = useState<'ALL' | AccountingTransactionType>('ALL');
  const [txMethodFilter, setTxMethodFilter] = useState<'ALL' | PaymentMethod>('ALL');
  const [txAccountFilter, setTxAccountFilter] = useState('ALL');

  // Modals & action dialogs
  const [accountModal, setAccountModal] = useState<{
    open: boolean;
    mode: 'create' | 'edit';
    account: Account | null;
  }>({ open: false, mode: 'create', account: null });
  const [expenseModal, setExpenseModal] = useState<{
    open: boolean;
    mode: 'create' | 'edit';
    expense: Expense | null;
  }>({ open: false, mode: 'create', expense: null });
  const [txModal, setTxModal] = useState<{ open: boolean; mode: FinancialEntryMode }>({
    open: false,
    mode: 'income',
  });
  const [confirmAction, setConfirmAction] = useState<{
    type: 'post-expense' | 'post-je' | 'reverse-je';
    id: number;
    label: string;
  } | null>(null);
  const [acting, setActing] = useState(false);

  const abortRef = useRef<AbortController | null>(null);

  function setTab(next: AccountingTab) {
    setSearchParams((prev) => {
      const p = new URLSearchParams(prev);
      if (next === 'overview') p.delete('tab');
      else p.set('tab', next);
      return p;
    });
  }

  const fetchAll = useCallback(
    async (options?: { showSpinner?: boolean }) => {
      if (dateInvalid) return;
      abortRef.current?.abort();
      const controller = new AbortController();
      abortRef.current = controller;

      if (options?.showSpinner) setRefreshing(true);
      else setLoading(true);
      setError(null);

      try {
        const dashParams =
          startDate || endDate
            ? { ...(startDate ? { startDate } : {}), ...(endDate ? { endDate } : {}) }
            : undefined;

        const [
          dashRes,
          acctRes,
          jeRes,
          jeReportRes,
          expRes,
          txRes,
          plRes,
          cfRes,
          tbRes,
          abRes,
          arRes,
          apRes,
        ] = await Promise.allSettled([
          getDashboardAccounting(dashParams, controller.signal),
          getAllAccounts(controller.signal),
          getAllJournalEntries(controller.signal),
          getJournalEntryReport(startDate || undefined, endDate || undefined, controller.signal),
          getAllExpenses(controller.signal),
          getAllFinancialTransactions(controller.signal),
          getProfitLossReport(startDate || undefined, endDate || undefined, controller.signal),
          getCashFlowSummary(startDate || undefined, endDate || undefined, controller.signal),
          getTrialBalanceReport(startDate || undefined, endDate || undefined, controller.signal),
          getAccountBalanceReport(controller.signal),
          getAccountsReceivableTotal(controller.signal),
          getAccountsPayableTotal(controller.signal),
        ]);

        if (controller.signal.aborted) return;

        // If core accounts & dashboard both failed with auth/network error, surface top-level error
        if (acctRes.status === 'rejected' && dashRes.status === 'rejected') {
          setError(normalizeApiError(acctRes.reason).message);
          return;
        }

        if (dashRes.status === 'fulfilled') setDashboard(dashRes.value);
        if (acctRes.status === 'fulfilled') setAccounts(acctRes.value);
        if (jeRes.status === 'fulfilled') setJournals(jeRes.value);
        if (jeReportRes.status === 'fulfilled') {
          const map: Record<string, boolean> = {};
          for (const row of jeReportRes.value) {
            if (row.reversedFlag === 'REVERSED') map[row.journalNumber] = true;
          }
          setReversedMap(map);
        }
        if (expRes.status === 'fulfilled') setExpenses(expRes.value);
        if (txRes.status === 'fulfilled') setTransactions(txRes.value);
        if (plRes.status === 'fulfilled') setProfitLoss(plRes.value);
        if (cfRes.status === 'fulfilled') setCashFlow(cfRes.value);
        if (tbRes.status === 'fulfilled') setTrialBalance(tbRes.value);
        if (abRes.status === 'fulfilled') setAccountBalanceReport(abRes.value);
        if (arRes.status === 'fulfilled') setArTotal(arRes.value);
        if (apRes.status === 'fulfilled') setApTotal(apRes.value);
      } catch (err) {
        if (axios.isCancel(err) || controller.signal.aborted) return;
        setError(normalizeApiError(err).message);
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    },
    [startDate, endDate, dateInvalid],
  );

  useEffect(() => {
    void fetchAll();
    return () => abortRef.current?.abort();
  }, [fetchAll]);

  // Filtered datasets
  const filteredAccounts = useMemo(() => {
    const q = debouncedAcctSearch.trim().toLowerCase();
    return accounts.filter((a) => {
      if (acctTypeFilter !== 'ALL' && a.accountType !== acctTypeFilter) return false;
      if (acctStatusFilter === 'ACTIVE' && !a.isActive) return false;
      if (acctStatusFilter === 'INACTIVE' && a.isActive) return false;
      if (q) {
        const hay = `${a.accountCode} ${a.accountName} ${a.description ?? ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [accounts, debouncedAcctSearch, acctTypeFilter, acctStatusFilter]);

  const filteredJournals = useMemo(() => {
    const q = debouncedJeSearch.trim().toLowerCase();
    return journals.filter((je) => {
      const reversed = Boolean(reversedMap[je.journalNumber]);
      if (jeStatusFilter === 'POSTED' && (je.status !== 'POSTED' || reversed)) return false;
      if (jeStatusFilter === 'DRAFT' && je.status !== 'DRAFT') return false;
      if (jeStatusFilter === 'REVERSED' && !reversed) return false;
      if (startDate && je.transactionDate.slice(0, 10) < startDate) return false;
      if (endDate && je.transactionDate.slice(0, 10) > endDate) return false;
      if (q) {
        const hay = `${je.journalNumber} ${je.description ?? ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [journals, reversedMap, debouncedJeSearch, jeStatusFilter, startDate, endDate]);

  const filteredExpenses = useMemo(() => {
    const q = debouncedExpSearch.trim().toLowerCase();
    return expenses.filter((e) => {
      if (expCatFilter !== 'ALL' && e.expenseCategory !== expCatFilter) return false;
      if (startDate && e.expenseDate.slice(0, 10) < startDate) return false;
      if (endDate && e.expenseDate.slice(0, 10) > endDate) return false;
      if (q) {
        const hay = `${e.expenseNumber} ${e.description ?? ''} ${e.notes ?? ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [expenses, debouncedExpSearch, expCatFilter, startDate, endDate]);

  const filteredTransactions = useMemo(() => {
    const q = debouncedTxSearch.trim().toLowerCase();
    return transactions.filter((t) => {
      if (txTypeFilter !== 'ALL' && t.transactionType !== txTypeFilter) return false;
      if (txMethodFilter !== 'ALL' && t.paymentMethod !== txMethodFilter) return false;
      if (txAccountFilter !== 'ALL' && String(t.accountId) !== txAccountFilter) return false;
      if (startDate && t.transactionDate.slice(0, 10) < startDate) return false;
      if (endDate && t.transactionDate.slice(0, 10) > endDate) return false;
      if (q) {
        const hay =
          `${t.transactionNumber} ${t.accountCode} ${t.accountName} ${t.description ?? ''}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [
    transactions,
    debouncedTxSearch,
    txTypeFilter,
    txMethodFilter,
    txAccountFilter,
    startDate,
    endDate,
  ]);

  const trialBalanceTotals = useMemo(() => {
    let debit = 0;
    let credit = 0;
    for (const r of trialBalance) {
      debit += r.debit;
      credit += r.credit;
    }
    const rd = Math.round((debit + Number.EPSILON) * 100) / 100;
    const rc = Math.round((credit + Number.EPSILON) * 100) / 100;
    return { debit: rd, credit: rc, balanced: Math.abs(rd - rc) < 0.01 };
  }, [trialBalance]);

  const balanceSheetGroups = useMemo(() => {
    const assets = accountBalanceReport.filter((r) => r.accountType === 'ASSET');
    const liabilities = accountBalanceReport.filter((r) => r.accountType === 'LIABILITY');
    const equity = accountBalanceReport.filter((r) => r.accountType === 'EQUITY');
    const sum = (rows: AccountBalanceRow[]) =>
      rows.reduce((acc, r) => acc + Number(r.currentBalance ?? 0), 0);
    return {
      assets,
      liabilities,
      equity,
      totalAssets: sum(assets),
      totalLiabilities: sum(liabilities),
      totalEquity: sum(equity),
    };
  }, [accountBalanceReport]);

  async function executeConfirmAction() {
    if (!confirmAction || acting) return;
    setActing(true);
    try {
      if (confirmAction.type === 'post-expense') {
        await postExpense(confirmAction.id);
        showToast({
          title: 'Expense posted',
          description: `${confirmAction.label} posted to ledger.`,
          variant: 'success',
        });
      } else if (confirmAction.type === 'post-je') {
        await postJournalEntry(confirmAction.id);
        showToast({
          title: 'Journal entry posted',
          description: `${confirmAction.label} posted.`,
          variant: 'success',
        });
      } else {
        await reverseJournalEntry(confirmAction.id);
        showToast({
          title: 'Reversal created',
          description: `Reversed ${confirmAction.label}.`,
          variant: 'info',
        });
      }
      void fetchAll({ showSpinner: true });
    } catch (err) {
      showToast({
        title: 'Action failed',
        description: normalizeApiError(err).message,
        variant: 'error',
      });
    } finally {
      setActing(false);
      setConfirmAction(null);
    }
  }

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">
            Finance & Insights
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink">Accounting</h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Chart of accounts, journal entries, expenses, financial transactions, and statements.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant="outline"
            size="sm"
            onClick={() => void fetchAll({ showSpinner: true })}
            isLoading={refreshing}
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && (
            <>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setTxModal({ open: true, mode: 'income' })}
              >
                <Plus className="h-3.5 w-3.5" />
                Record Txn
              </Button>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setExpenseModal({ open: true, mode: 'create', expense: null })}
              >
                <Receipt className="h-3.5 w-3.5" />
                New Expense
              </Button>
              <Button
                variant="primary"
                size="sm"
                onClick={() => setAccountModal({ open: true, mode: 'create', account: null })}
              >
                <Plus className="h-3.5 w-3.5" />
                New Account
              </Button>
            </>
          )}
        </div>
      </div>

      {!canWrite && (
        <Alert variant="info" title="Read-only accounting access">
          You have view access. Creating/editing accounts, expenses, financial transactions, and
          posting/reversing journal entries require <strong>ADMIN</strong> or{' '}
          <strong>ACCOUNTANT</strong> permissions.
        </Alert>
      )}

      {/* Global Date Range Filter */}
      <Card className="p-4">
        <div className="flex flex-wrap items-center gap-3 text-xs">
          <span className="font-semibold text-ink-secondary">Reporting Period:</span>
          <input
            type="date"
            aria-label="Start date"
            value={startDate}
            onChange={(e) => setStartDate(e.target.value)}
            className={selectClasses}
          />
          <span className="text-ink-muted">to</span>
          <input
            type="date"
            aria-label="End date"
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
            className={selectClasses}
          />
          {(startDate || endDate) && (
            <Button
              variant="ghost"
              size="sm"
              onClick={() => {
                setStartDate('');
                setEndDate('');
              }}
            >
              Clear period
            </Button>
          )}
          <span className="ml-auto text-[11px] text-ink-muted">
            Applies to Dashboard KPIs, Profit & Loss, Cash Flow, Trial Balance, and date-filtered lists.
          </span>
        </div>
        {dateInvalid && (
          <div className="mt-3">
            <Alert variant="warning">Start date cannot be after end date.</Alert>
          </div>
        )}
        {!dateInvalid && singleSidedDate && (
          <div className="mt-3">
            <Alert variant="info">
              Select both <strong>Start Date</strong> and <strong>End Date</strong> to filter Profit
              & Loss, Cash Flow, and Trial Balance (backend ignores a single-sided range on those
              report endpoints).
            </Alert>
          </div>
        )}
      </Card>

      {/* KPI Dashboard Cards */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-2">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Income
              </p>
              {loading && !dashboard ? (
                <Skeleton className="mt-2 h-7 w-24" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-success">
                  {formatCurrency(dashboard?.totalIncome ?? profitLoss?.totalIncome)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">From posted journal entries</p>
            </div>
            <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-emerald-200 bg-success-soft text-success">
              <TrendingUp className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-2">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Expenses
              </p>
              {loading && !dashboard ? (
                <Skeleton className="mt-2 h-7 w-24" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-danger">
                  {formatCurrency(dashboard?.totalExpenses ?? profitLoss?.totalExpenses)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">From posted journal entries</p>
            </div>
            <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-red-200 bg-danger-soft text-danger">
              <TrendingDown className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-2">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Net Profit
              </p>
              {loading && !dashboard ? (
                <Skeleton className="mt-2 h-7 w-24" />
              ) : (
                <p
                  className={`mt-1.5 tabular-nums text-2xl font-bold ${
                    Number(dashboard?.netProfit ?? profitLoss?.netProfit ?? 0) < 0
                      ? 'text-danger'
                      : 'text-ink'
                  }`}
                >
                  {formatCurrency(dashboard?.netProfit ?? profitLoss?.netProfit)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                {formatCount(dashboard?.postedEntryCount)} posted entries
              </p>
            </div>
            <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-line bg-brand-soft text-brand">
              <IndianRupee className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-2">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Cash & Bank Balance
              </p>
              {loading && !dashboard ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <div className="mt-1.5 space-y-0.5 text-xs">
                  <div className="flex items-center justify-between gap-3">
                    <span className="inline-flex items-center gap-1 text-ink-muted">
                      <Banknote className="h-3.5 w-3.5" /> Cash:
                    </span>
                    <span className="tabular-nums font-bold text-ink">
                      {formatCurrency(dashboard?.cashBalance)}
                    </span>
                  </div>
                  <div className="flex items-center justify-between gap-3">
                    <span className="inline-flex items-center gap-1 text-ink-muted">
                      <Landmark className="h-3.5 w-3.5" /> Bank:
                    </span>
                    <span className="tabular-nums font-bold text-ink">
                      {formatCurrency(dashboard?.bankBalance)}
                    </span>
                  </div>
                </div>
              )}
            </div>
            <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-line bg-info-soft text-info">
              <Wallet className="h-5 w-5" />
            </div>
          </div>
        </Card>
      </div>

      {/* AR / AP Strip */}
      <div className="grid gap-4 sm:grid-cols-2">
        <Card className="flex items-center justify-between gap-4 p-4 sm:px-5">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
              Accounts Receivable (Customers)
            </p>
            <p className="mt-1 tabular-nums text-xl font-bold text-ink">
              {formatCurrency(arTotal ?? dashboard?.receivables)}
            </p>
          </div>
          <Link to="/customers">
            <Button variant="outline" size="sm">
              View Customers
              <ArrowUpRight className="h-3.5 w-3.5" />
            </Button>
          </Link>
        </Card>

        <Card className="flex items-center justify-between gap-4 p-4 sm:px-5">
          <div>
            <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
              Accounts Payable (Procurements)
            </p>
            <p className="mt-1 tabular-nums text-xl font-bold text-danger">
              {formatCurrency(apTotal ?? dashboard?.payables)}
            </p>
          </div>
          <Link to="/procurements">
            <Button variant="outline" size="sm">
              View Procurements
              <ArrowUpRight className="h-3.5 w-3.5" />
            </Button>
          </Link>
        </Card>
      </div>

      {/* Main Tabbed Workspace */}
      {error ? (
        <Card className="p-6">
          <ErrorState
            title="Could not load accounting data"
            message={error}
            onRetry={() => void fetchAll()}
          />
        </Card>
      ) : (
        <Card>
          <div className="flex items-center gap-1 overflow-x-auto border-b border-line px-5 pt-2 sm:px-6">
            {(
              [
                { id: 'overview', label: 'Overview', icon: BookOpen },
                { id: 'accounts', label: `Chart of Accounts (${accounts.length})`, icon: Landmark },
                { id: 'journals', label: `Journal Entries (${journals.length})`, icon: BookOpen },
                { id: 'expenses', label: `Expenses (${expenses.length})`, icon: Receipt },
                {
                  id: 'transactions',
                  label: `Transactions (${transactions.length})`,
                  icon: ArrowDownLeft,
                },
                { id: 'statements', label: 'Statements', icon: FileSpreadsheet },
              ] as { id: AccountingTab; label: string; icon: typeof BookOpen }[]
            ).map((tab) => {
              const Icon = tab.icon;
              const active = activeTab === tab.id;
              return (
                <button
                  key={tab.id}
                  type="button"
                  onClick={() => setTab(tab.id)}
                  className={[
                    'inline-flex cursor-pointer items-center gap-1.5 border-b-2 px-3.5 py-3 text-xs font-semibold whitespace-nowrap transition-colors',
                    active
                      ? 'border-brand text-brand'
                      : 'border-transparent text-ink-muted hover:text-ink',
                  ].join(' ')}
                >
                  <Icon className="h-3.5 w-3.5" />
                  {tab.label}
                </button>
              );
            })}
          </div>

          {/* OVERVIEW TAB */}
          {activeTab === 'overview' && (
            <div className="p-5 sm:p-6 space-y-5">
              <div className="flex items-center justify-between">
                <h3 className="text-sm font-semibold text-ink">Recent Journal Entries</h3>
                <Button variant="ghost" size="sm" onClick={() => setTab('journals')}>
                  View all
                </Button>
              </div>
              {journals.length === 0 ? (
                <EmptyState
                  icon={BookOpen}
                  title="No journal entries yet"
                  description="Journal entries posted by Sales, Procurements, and Expenses will appear here."
                />
              ) : (
                <div className="divide-y divide-line rounded-xl border border-line">
                  {journals.slice(0, 6).map((je) => {
                    const totals = computeJournalEntryTotals(je.lines);
                    return (
                      <Link
                        key={je.id}
                        to={`/accounting/journal-entries/${je.id}`}
                        className="flex flex-wrap items-center justify-between gap-3 px-4 py-3 text-xs transition-colors hover:bg-surface-subtle"
                      >
                        <div className="min-w-0">
                          <div className="flex items-center gap-2">
                            <span className="font-mono font-bold text-ink">
                              {je.journalNumber}
                            </span>
                            <JournalStatusBadge
                              status={je.status}
                              reversed={Boolean(reversedMap[je.journalNumber])}
                            />
                          </div>
                          <p className="mt-0.5 truncate text-ink-muted">
                            {je.description || '—'} · {formatDateTime(je.transactionDate)}
                          </p>
                        </div>
                        <span className="tabular-nums font-bold text-ink">
                          {formatCurrency(totals.totalDebit)}
                        </span>
                      </Link>
                    );
                  })}
                </div>
              )}

              <div className="grid gap-3 sm:grid-cols-3">
                {[
                  { label: 'Trial Balance', sub: 'trial-balance' as StatementSubTab },
                  { label: 'Profit & Loss Statement', sub: 'profit-loss' as StatementSubTab },
                  { label: 'Cash Flow Summary', sub: 'cash-flow' as StatementSubTab },
                ].map((item) => (
                  <button
                    key={item.sub}
                    type="button"
                    onClick={() => {
                      setStatementTab(item.sub);
                      setTab('statements');
                    }}
                    className="flex cursor-pointer items-center justify-between rounded-xl border border-line bg-surface-subtle px-4 py-3 text-left text-xs font-semibold text-ink transition-colors hover:border-brand hover:bg-brand-soft/40"
                  >
                    <span>{item.label}</span>
                    <ArrowUpRight className="h-4 w-4 text-brand" />
                  </button>
                ))}
              </div>
            </div>
          )}

          {/* CHART OF ACCOUNTS TAB */}
          {activeTab === 'accounts' && (
            <>
              <div className="flex flex-wrap items-center gap-2.5 border-b border-line bg-surface-subtle/60 px-5 py-3.5 sm:px-6">
                <div className="relative min-w-[200px] flex-1">
                  <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                  <input
                    type="text"
                    placeholder="Search account code or name…"
                    value={acctSearch}
                    onChange={(e) => setAcctSearch(e.target.value)}
                    className="h-9.5 w-full rounded-lg border border-line-strong bg-white pr-3 pl-9 text-xs text-ink"
                  />
                </div>
                <select
                  aria-label="Filter by account type"
                  value={acctTypeFilter}
                  onChange={(e) => setAcctTypeFilter(e.target.value as 'ALL' | AccountType)}
                  className={selectClasses}
                >
                  <option value="ALL">All Types</option>
                  {ACCOUNT_TYPES.map((t) => (
                    <option key={t} value={t}>
                      {ACCOUNT_TYPE_LABELS[t]}
                    </option>
                  ))}
                </select>
                <select
                  aria-label="Filter by account status"
                  value={acctStatusFilter}
                  onChange={(e) =>
                    setAcctStatusFilter(e.target.value as 'ALL' | 'ACTIVE' | 'INACTIVE')
                  }
                  className={selectClasses}
                >
                  <option value="ALL">All Statuses</option>
                  <option value="ACTIVE">Active</option>
                  <option value="INACTIVE">Inactive</option>
                </select>
              </div>

              {filteredAccounts.length === 0 ? (
                <EmptyState
                  icon={Landmark}
                  title="No matching accounts"
                  description="Adjust your search or create a new account in the Chart of Accounts."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full min-w-[780px] border-collapse text-left text-sm">
                    <thead>
                      <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                        <th className="px-5 py-3">Account</th>
                        <th className="px-4 py-3">Type</th>
                        <th className="px-4 py-3 text-right">Opening Balance</th>
                        <th className="px-4 py-3 text-right">Current Balance</th>
                        <th className="px-4 py-3">Status</th>
                        <th className="px-5 py-3 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {filteredAccounts.map((acct) => (
                        <tr key={acct.id} className="hover:bg-surface-subtle/70">
                          <td className="px-5 py-3.5">
                            <Link
                              to={`/accounting/accounts/${acct.id}`}
                              className="font-semibold text-ink hover:text-brand"
                            >
                              {acct.accountName}
                            </Link>
                            <div className="font-mono text-[11px] text-ink-muted">
                              {acct.accountCode}
                            </div>
                          </td>
                          <td className="px-4 py-3.5 whitespace-nowrap">
                            <AccountTypeBadge type={acct.accountType} />
                          </td>
                          <td className="px-4 py-3.5 text-right text-xs tabular-nums text-ink-secondary">
                            {formatCurrency(acct.openingBalance ?? 0)}
                          </td>
                          <td className="px-4 py-3.5 text-right text-xs font-bold tabular-nums text-ink">
                            {formatCurrency(acct.currentBalance ?? 0)}
                          </td>
                          <td className="px-4 py-3.5 whitespace-nowrap">
                            <Badge variant={acct.isActive ? 'success' : 'danger'}>
                              {acct.isActive ? 'Active' : 'Inactive'}
                            </Badge>
                          </td>
                          <td className="px-5 py-3.5 text-right whitespace-nowrap">
                            <div className="flex items-center justify-end gap-1">
                              <Link
                                to={`/accounting/accounts/${acct.id}`}
                                className="rounded-lg p-1.5 text-ink-muted hover:bg-canvas hover:text-brand"
                                title="View account & general ledger"
                              >
                                <Eye className="h-4 w-4" />
                              </Link>
                              {canWrite && (
                                <button
                                  type="button"
                                  onClick={() =>
                                    setAccountModal({ open: true, mode: 'edit', account: acct })
                                  }
                                  className="cursor-pointer rounded-lg p-1.5 text-ink-muted hover:bg-canvas hover:text-ink"
                                  title="Edit account"
                                >
                                  <Pencil className="h-4 w-4" />
                                </button>
                              )}
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}

          {/* JOURNAL ENTRIES TAB */}
          {activeTab === 'journals' && (
            <>
              <div className="space-y-2.5 border-b border-line bg-surface-subtle/60 px-5 py-3.5 sm:px-6">
                <div className="flex flex-wrap items-center gap-2.5">
                  <div className="relative min-w-[200px] flex-1">
                    <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                    <input
                      type="text"
                      placeholder="Search journal # or description…"
                      value={jeSearch}
                      onChange={(e) => setJeSearch(e.target.value)}
                      className="h-9.5 w-full rounded-lg border border-line-strong bg-white pr-3 pl-9 text-xs text-ink"
                    />
                  </div>
                  <select
                    aria-label="Filter journal status"
                    value={jeStatusFilter}
                    onChange={(e) =>
                      setJeStatusFilter(
                        e.target.value as 'ALL' | 'POSTED' | 'DRAFT' | 'REVERSED',
                      )
                    }
                    className={selectClasses}
                  >
                    <option value="ALL">All Statuses</option>
                    <option value="POSTED">Posted</option>
                    <option value="DRAFT">Draft</option>
                    <option value="REVERSED">Reversed</option>
                  </select>
                </div>
                <p className="text-[11px] text-ink-muted">
                  Manual multi-line journal creation is disabled because the backend does not expose
                  an endpoint to add <code className="font-mono">JournalEntryLine</code> records to
                  a draft header. Existing balanced entries can be posted or reversed here.
                </p>
              </div>

              {filteredJournals.length === 0 ? (
                <EmptyState
                  icon={BookOpen}
                  title="No matching journal entries"
                  description="Try clearing your search or status/date filters."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full min-w-[860px] border-collapse text-left text-sm">
                    <thead>
                      <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                        <th className="px-5 py-3">Journal #</th>
                        <th className="px-4 py-3">Date</th>
                        <th className="px-4 py-3">Description</th>
                        <th className="px-4 py-3">Status</th>
                        <th className="px-4 py-3 text-right">Debit</th>
                        <th className="px-4 py-3 text-right">Credit</th>
                        <th className="px-5 py-3 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {filteredJournals.map((je) => {
                        const totals = computeJournalEntryTotals(je.lines);
                        const reversed = Boolean(reversedMap[je.journalNumber]);
                        return (
                          <tr key={je.id} className="hover:bg-surface-subtle/70">
                            <td className="px-5 py-3.5">
                              <Link
                                to={`/accounting/journal-entries/${je.id}`}
                                className="font-mono text-xs font-bold text-ink hover:text-brand"
                              >
                                {je.journalNumber}
                              </Link>
                              <div className="text-[11px] text-ink-muted">
                                {je.lines?.length ?? 0} lines
                              </div>
                            </td>
                            <td className="px-4 py-3.5 text-xs whitespace-nowrap text-ink-secondary">
                              {formatDateTime(je.transactionDate)}
                            </td>
                            <td className="max-w-xs px-4 py-3.5 text-xs text-ink-secondary">
                              <span className="line-clamp-1">{je.description || '—'}</span>
                            </td>
                            <td className="px-4 py-3.5 whitespace-nowrap">
                              <JournalStatusBadge status={je.status} reversed={reversed} />
                            </td>
                            <td className="px-4 py-3.5 text-right text-xs font-semibold tabular-nums text-ink">
                              {formatCurrency(totals.totalDebit)}
                            </td>
                            <td className="px-4 py-3.5 text-right text-xs font-semibold tabular-nums text-ink">
                              {formatCurrency(totals.totalCredit)}
                            </td>
                            <td className="px-5 py-3.5 text-right whitespace-nowrap">
                              <div className="flex items-center justify-end gap-1">
                                <Link
                                  to={`/accounting/journal-entries/${je.id}`}
                                  className="rounded-lg p-1.5 text-ink-muted hover:bg-canvas hover:text-brand"
                                  title="View details"
                                >
                                  <Eye className="h-4 w-4" />
                                </Link>
                                {canWrite && je.status === 'DRAFT' && totals.isBalanced && (je.lines?.length ?? 0) > 0 && (
                                  <button
                                    type="button"
                                    onClick={() =>
                                      setConfirmAction({
                                        type: 'post-je',
                                        id: je.id,
                                        label: je.journalNumber,
                                      })
                                    }
                                    className="cursor-pointer rounded-lg p-1.5 text-success hover:bg-success-soft"
                                    title="Post entry"
                                  >
                                    <CheckCircle2 className="h-4 w-4" />
                                  </button>
                                )}
                                {canWrite &&
                                  je.status === 'POSTED' &&
                                  !reversed &&
                                  !je.journalNumber?.startsWith('REV-') && (
                                  <button
                                    type="button"
                                    onClick={() =>
                                      setConfirmAction({
                                        type: 'reverse-je',
                                        id: je.id,
                                        label: je.journalNumber,
                                      })
                                    }
                                    className="cursor-pointer rounded-lg p-1.5 text-danger hover:bg-danger-soft"
                                    title="Reverse entry"
                                  >
                                    <RotateCcw className="h-4 w-4" />
                                  </button>
                                )}
                              </div>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}

          {/* EXPENSES TAB */}
          {activeTab === 'expenses' && (
            <>
              <div className="flex flex-wrap items-center gap-2.5 border-b border-line bg-surface-subtle/60 px-5 py-3.5 sm:px-6">
                <div className="relative min-w-[200px] flex-1">
                  <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                  <input
                    type="text"
                    placeholder="Search expense # or description…"
                    value={expSearch}
                    onChange={(e) => setExpSearch(e.target.value)}
                    className="h-9.5 w-full rounded-lg border border-line-strong bg-white pr-3 pl-9 text-xs text-ink"
                  />
                </div>
                <select
                  aria-label="Filter by expense category"
                  value={expCatFilter}
                  onChange={(e) => setExpCatFilter(e.target.value as 'ALL' | ExpenseCategory)}
                  className={selectClasses}
                >
                  <option value="ALL">All Categories</option>
                  {EXPENSE_CATEGORIES.map((c) => (
                    <option key={c} value={c}>
                      {EXPENSE_CATEGORY_LABELS[c]}
                    </option>
                  ))}
                </select>
              </div>

              {filteredExpenses.length === 0 ? (
                <EmptyState
                  icon={Receipt}
                  title="No expenses found"
                  description="Record operational expenses like electricity, labour, maintenance, or transport."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full min-w-[800px] border-collapse text-left text-sm">
                    <thead>
                      <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                        <th className="px-5 py-3">Expense #</th>
                        <th className="px-4 py-3">Date</th>
                        <th className="px-4 py-3">Category</th>
                        <th className="px-4 py-3">Method</th>
                        <th className="px-4 py-3">Description</th>
                        <th className="px-4 py-3 text-right">Amount</th>
                        <th className="px-4 py-3">Status</th>
                        <th className="px-5 py-3 text-right">Actions</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {filteredExpenses.map((exp) => (
                        <tr key={exp.id} className="hover:bg-surface-subtle/70">
                          <td className="px-5 py-3.5 font-mono text-xs font-semibold text-ink">
                            {exp.expenseNumber}
                          </td>
                          <td className="px-4 py-3.5 text-xs whitespace-nowrap text-ink-secondary">
                            {formatDateTime(exp.expenseDate)}
                          </td>
                          <td className="px-4 py-3.5 whitespace-nowrap">
                            <ExpenseCategoryBadge category={exp.expenseCategory} />
                          </td>
                          <td className="px-4 py-3.5 whitespace-nowrap">
                            <PaymentMethodBadge method={exp.paymentMethod} />
                          </td>
                          <td className="max-w-xs px-4 py-3.5 text-xs text-ink-secondary">
                            <span className="line-clamp-1">{exp.description || '—'}</span>
                          </td>
                          <td className="px-4 py-3.5 text-right text-xs font-bold tabular-nums text-danger">
                            {formatCurrency(exp.amount)}
                          </td>
                          <td className="px-4 py-3.5 whitespace-nowrap">
                            <Badge variant={exp.posted ? 'success' : 'neutral'}>
                              {exp.posted ? 'Posted' : 'Draft'}
                            </Badge>
                          </td>
                          <td className="px-5 py-3.5 text-right whitespace-nowrap">
                            {canWrite && !exp.posted && (
                              <div className="flex items-center justify-end gap-1">
                                <button
                                  type="button"
                                  onClick={() =>
                                    setExpenseModal({ open: true, mode: 'edit', expense: exp })
                                  }
                                  className="cursor-pointer rounded-lg p-1.5 text-ink-muted hover:bg-canvas hover:text-ink"
                                  title="Edit draft expense"
                                >
                                  <Pencil className="h-4 w-4" />
                                </button>
                                <button
                                  type="button"
                                  onClick={() =>
                                    setConfirmAction({
                                      type: 'post-expense',
                                      id: exp.id,
                                      label: exp.expenseNumber,
                                    })
                                  }
                                  className="cursor-pointer rounded-lg p-1.5 text-success hover:bg-success-soft"
                                  title="Post expense"
                                >
                                  <CheckCircle2 className="h-4 w-4" />
                                </button>
                              </div>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}

          {/* FINANCIAL TRANSACTIONS TAB */}
          {activeTab === 'transactions' && (
            <>
              <div className="flex flex-wrap items-center gap-2.5 border-b border-line bg-surface-subtle/60 px-5 py-3.5 sm:px-6">
                <div className="relative min-w-[200px] flex-1">
                  <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                  <input
                    type="text"
                    placeholder="Search txn #, account, description…"
                    value={txSearch}
                    onChange={(e) => setTxSearch(e.target.value)}
                    className="h-9.5 w-full rounded-lg border border-line-strong bg-white pr-3 pl-9 text-xs text-ink"
                  />
                </div>
                <select
                  aria-label="Filter by account"
                  value={txAccountFilter}
                  onChange={(e) => setTxAccountFilter(e.target.value)}
                  className={selectClasses}
                >
                  <option value="ALL">All Accounts</option>
                  {accounts.map((a) => (
                    <option key={a.id} value={String(a.id)}>
                      {a.accountCode} — {a.accountName}
                    </option>
                  ))}
                </select>
                <select
                  aria-label="Filter by type"
                  value={txTypeFilter}
                  onChange={(e) =>
                    setTxTypeFilter(e.target.value as 'ALL' | AccountingTransactionType)
                  }
                  className={selectClasses}
                >
                  <option value="ALL">All Types</option>
                  {ACCOUNTING_TRANSACTION_TYPES.map((t) => (
                    <option key={t} value={t}>
                      {ACCOUNTING_TRANSACTION_TYPE_LABELS[t]}
                    </option>
                  ))}
                </select>
                <select
                  aria-label="Filter by payment method"
                  value={txMethodFilter}
                  onChange={(e) => setTxMethodFilter(e.target.value as 'ALL' | PaymentMethod)}
                  className={selectClasses}
                >
                  <option value="ALL">All Methods</option>
                  {PAYMENT_METHODS.map((m) => (
                    <option key={m} value={m}>
                      {PAYMENT_METHOD_LABELS[m]}
                    </option>
                  ))}
                </select>
              </div>

              {filteredTransactions.length === 0 ? (
                <EmptyState
                  icon={CreditCard}
                  title="No matching financial transactions"
                  description="Income, expense, and account transfer records appear here."
                />
              ) : (
                <div className="overflow-x-auto">
                  <table className="w-full min-w-[820px] border-collapse text-left text-sm">
                    <thead>
                      <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                        <th className="px-5 py-3">Txn #</th>
                        <th className="px-4 py-3">Date</th>
                        <th className="px-4 py-3">Account</th>
                        <th className="px-4 py-3">Type</th>
                        <th className="px-4 py-3">Method</th>
                        <th className="px-4 py-3">Description</th>
                        <th className="px-5 py-3 text-right">Amount</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {filteredTransactions.map((tx) => (
                        <tr key={tx.id} className="hover:bg-surface-subtle/70">
                          <td className="px-5 py-3.5 font-mono text-xs font-semibold text-ink">
                            {tx.transactionNumber}
                          </td>
                          <td className="px-4 py-3.5 text-xs whitespace-nowrap text-ink-secondary">
                            {formatDateTime(tx.transactionDate)}
                          </td>
                          <td className="px-4 py-3.5">
                            <Link
                              to={`/accounting/accounts/${tx.accountId}`}
                              className="text-xs font-semibold text-ink hover:text-brand"
                            >
                              {tx.accountName}
                            </Link>
                            <div className="font-mono text-[11px] text-ink-muted">
                              {tx.accountCode}
                            </div>
                          </td>
                          <td className="px-4 py-3.5 whitespace-nowrap">
                            <AccountingTxTypeBadge type={tx.transactionType} />
                          </td>
                          <td className="px-4 py-3.5 whitespace-nowrap">
                            <PaymentMethodBadge method={tx.paymentMethod} />
                          </td>
                          <td className="max-w-xs px-4 py-3.5 text-xs text-ink-secondary">
                            <span className="line-clamp-1">{tx.description || '—'}</span>
                          </td>
                          <td className="px-5 py-3.5 text-right text-xs font-bold whitespace-nowrap tabular-nums text-ink">
                            {formatCurrency(tx.amount)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}

          {/* STATEMENTS TAB */}
          {activeTab === 'statements' && (
            <div className="p-5 sm:p-6 space-y-5">
              <div className="flex flex-wrap gap-1.5 rounded-xl border border-line bg-canvas p-1">
                {(
                  [
                    { id: 'trial-balance', label: 'Trial Balance' },
                    { id: 'profit-loss', label: 'Profit & Loss' },
                    { id: 'balance-sheet', label: 'Balance Sheet (Balances)' },
                    { id: 'cash-flow', label: 'Cash Flow' },
                    { id: 'ar-ap', label: 'AR & AP' },
                    { id: 'account-balance', label: 'Account Balance Report' },
                  ] as { id: StatementSubTab; label: string }[]
                ).map((st) => (
                  <button
                    key={st.id}
                    type="button"
                    onClick={() => setStatementTab(st.id)}
                    className={[
                      'cursor-pointer rounded-lg px-3 py-1.5 text-xs font-semibold transition-all',
                      statementTab === st.id
                        ? 'bg-white text-ink shadow-xs'
                        : 'text-ink-muted hover:text-ink',
                    ].join(' ')}
                  >
                    {st.label}
                  </button>
                ))}
              </div>

              {statementTab === 'trial-balance' && (
                <div className="space-y-3">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <h3 className="text-sm font-semibold text-ink">Trial Balance</h3>
                    <Badge variant={trialBalanceTotals.balanced ? 'success' : 'warning'}>
                      {trialBalanceTotals.balanced ? 'Balanced' : 'Out of Balance'}
                    </Badge>
                  </div>
                  <div className="overflow-x-auto rounded-xl border border-line">
                    <table className="w-full min-w-[640px] border-collapse text-left text-sm">
                      <thead className="border-b border-line bg-surface-subtle text-[11px] font-semibold text-ink-muted uppercase">
                        <tr>
                          <th className="px-4 py-3">Code</th>
                          <th className="px-4 py-3">Account</th>
                          <th className="px-4 py-3">Type</th>
                          <th className="px-4 py-3 text-right">Debit</th>
                          <th className="px-4 py-3 text-right">Credit</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {trialBalance.map((row) => (
                          <tr key={row.accountCode}>
                            <td className="px-4 py-2.5 font-mono text-xs text-ink-muted">
                              {row.accountCode}
                            </td>
                            <td className="px-4 py-2.5 text-xs font-medium text-ink">
                              {row.accountName}
                            </td>
                            <td className="px-4 py-2.5">
                              <AccountTypeBadge type={row.accountType} />
                            </td>
                            <td className="px-4 py-2.5 text-right text-xs tabular-nums text-ink">
                              {row.debit > 0 ? formatCurrency(row.debit) : '—'}
                            </td>
                            <td className="px-4 py-2.5 text-right text-xs tabular-nums text-ink">
                              {row.credit > 0 ? formatCurrency(row.credit) : '—'}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                      <tfoot className="border-t-2 border-line bg-surface-subtle text-xs font-bold text-ink">
                        <tr>
                          <td colSpan={3} className="px-4 py-3 uppercase">
                            Totals
                          </td>
                          <td className="px-4 py-3 text-right tabular-nums">
                            {formatCurrency(trialBalanceTotals.debit)}
                          </td>
                          <td className="px-4 py-3 text-right tabular-nums">
                            {formatCurrency(trialBalanceTotals.credit)}
                          </td>
                        </tr>
                      </tfoot>
                    </table>
                  </div>
                </div>
              )}

              {statementTab === 'profit-loss' && (
                <div className="space-y-4">
                  <h3 className="text-sm font-semibold text-ink">Profit & Loss Statement</h3>
                  <div className="divide-y divide-line rounded-xl border border-line bg-surface-subtle/50 text-sm">
                    {[
                      { label: 'Total Income', val: profitLoss?.totalIncome, color: 'text-success' },
                      { label: 'Gross Profit', val: profitLoss?.grossProfit, color: 'text-ink' },
                      { label: 'Operating Income', val: profitLoss?.operatingIncome, color: 'text-ink' },
                      { label: 'Total Expenses', val: profitLoss?.totalExpenses, color: 'text-danger' },
                      {
                        label: 'Operating Expenses',
                        val: profitLoss?.operatingExpenses,
                        color: 'text-danger',
                      },
                      {
                        label: 'Net Profit / (Loss)',
                        val: profitLoss?.netProfit,
                        color: Number(profitLoss?.netProfit ?? 0) < 0 ? 'text-danger' : 'text-brand',
                        bold: true,
                      },
                    ].map((row) => (
                      <div
                        key={row.label}
                        className={`flex items-center justify-between px-5 py-3.5 ${
                          row.bold ? 'bg-white text-base font-bold' : ''
                        }`}
                      >
                        <span className="text-ink-secondary">{row.label}</span>
                        <span className={`tabular-nums font-semibold ${row.color}`}>
                          {formatCurrency(row.val)}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {statementTab === 'balance-sheet' && (
                <div className="space-y-4">
                  <Alert variant="info" title="No dedicated Balance Sheet backend endpoint">
                    Grouped directly from <code className="font-mono">/api/v1/reports/accounting/account-balance</code>{' '}
                    for ASSET, LIABILITY, and EQUITY accounts. Retained earnings / net income close
                    are not calculated on a separate backend Balance Sheet endpoint.
                  </Alert>
                  <div className="grid gap-4 lg:grid-cols-3">
                    {[
                      { title: 'Assets', rows: balanceSheetGroups.assets, total: balanceSheetGroups.totalAssets },
                      {
                        title: 'Liabilities',
                        rows: balanceSheetGroups.liabilities,
                        total: balanceSheetGroups.totalLiabilities,
                      },
                      { title: 'Equity', rows: balanceSheetGroups.equity, total: balanceSheetGroups.totalEquity },
                    ].map((group) => (
                      <div key={group.title} className="rounded-xl border border-line">
                        <div className="border-b border-line bg-surface-subtle px-4 py-3 text-xs font-bold uppercase text-ink">
                          {group.title}
                        </div>
                        <div className="divide-y divide-line">
                          {group.rows.length === 0 ? (
                            <p className="px-4 py-4 text-xs text-ink-muted">No accounts.</p>
                          ) : (
                            group.rows.map((r) => (
                              <div
                                key={r.accountCode}
                                className="flex items-center justify-between px-4 py-2.5 text-xs"
                              >
                                <span className="text-ink">{r.accountName}</span>
                                <span className="tabular-nums font-medium text-ink">
                                  {formatCurrency(r.currentBalance)}
                                </span>
                              </div>
                            ))
                          )}
                        </div>
                        <div className="flex items-center justify-between border-t border-line bg-surface-subtle px-4 py-2.5 text-xs font-bold text-ink">
                          <span>Total {group.title}</span>
                          <span className="tabular-nums">{formatCurrency(group.total)}</span>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {statementTab === 'cash-flow' && (
                <div className="space-y-4">
                  <Card className="p-6">
                    <p className="text-xs font-semibold tracking-wider text-ink-muted uppercase">
                      Net Cash Flow (Backend Summary)
                    </p>
                    <p
                      className={`mt-2 tabular-nums text-3xl font-bold ${
                        Number(cashFlow ?? 0) < 0 ? 'text-danger' : 'text-success'
                      }`}
                    >
                      {formatCurrency(cashFlow)}
                    </p>
                  </Card>
                  <Alert variant="info" title="Backend calculation methodology">
                    <code className="font-mono">/api/v1/reports/accounting/cash-flow</code> returns
                    a single net figure computed from <strong>CASH</strong> and{' '}
                    <strong>BANK_TRANSFER</strong> financial transactions (INCOME minus EXPENSE).
                    Transfers, adjustments, UPI, and cheque entries are excluded by the backend.
                  </Alert>
                </div>
              )}

              {statementTab === 'ar-ap' && (
                <div className="grid gap-4 sm:grid-cols-2">
                  <Card className="p-5">
                    <p className="text-xs font-semibold tracking-wider text-ink-muted uppercase">
                      Accounts Receivable
                    </p>
                    <p className="mt-2 tabular-nums text-2xl font-bold text-ink">
                      {formatCurrency(arTotal)}
                    </p>
                    <p className="mt-1 text-xs text-ink-muted">
                      Sum of active customer outstanding balances.
                    </p>
                  </Card>
                  <Card className="p-5">
                    <p className="text-xs font-semibold tracking-wider text-ink-muted uppercase">
                      Accounts Payable
                    </p>
                    <p className="mt-2 tabular-nums text-2xl font-bold text-danger">
                      {formatCurrency(apTotal)}
                    </p>
                    <p className="mt-1 text-xs text-ink-muted">
                      Sum of active procurement balance amounts.
                    </p>
                  </Card>
                </div>
              )}

              {statementTab === 'account-balance' && (
                <div className="overflow-x-auto rounded-xl border border-line">
                  <table className="w-full min-w-[540px] border-collapse text-left text-sm">
                    <thead className="border-b border-line bg-surface-subtle text-[11px] font-semibold text-ink-muted uppercase">
                      <tr>
                        <th className="px-4 py-3">Code</th>
                        <th className="px-4 py-3">Account</th>
                        <th className="px-4 py-3">Type</th>
                        <th className="px-4 py-3 text-right">Current Balance</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-line">
                      {accountBalanceReport.map((row) => (
                        <tr key={row.accountCode}>
                          <td className="px-4 py-2.5 font-mono text-xs text-ink-muted">
                            {row.accountCode}
                          </td>
                          <td className="px-4 py-2.5 text-xs font-medium text-ink">
                            {row.accountName}
                          </td>
                          <td className="px-4 py-2.5">
                            <AccountTypeBadge type={row.accountType} />
                          </td>
                          <td className="px-4 py-2.5 text-right text-xs font-bold tabular-nums text-ink">
                            {formatCurrency(row.currentBalance)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}
        </Card>
      )}

      {/* Modals */}
      <AccountFormModal
        open={accountModal.open}
        mode={accountModal.mode}
        account={accountModal.account}
        onClose={() => setAccountModal({ open: false, mode: 'create', account: null })}
        onSaved={(saved, mode) => {
          setAccountModal({ open: false, mode: 'create', account: null });
          showToast({
            title: mode === 'create' ? 'Account created' : 'Account updated',
            description: `${saved.accountCode} · ${saved.accountName}`,
            variant: 'success',
          });
          void fetchAll({ showSpinner: true });
        }}
      />

      <ExpenseFormModal
        open={expenseModal.open}
        mode={expenseModal.mode}
        expense={expenseModal.expense}
        onClose={() => setExpenseModal({ open: false, mode: 'create', expense: null })}
        onSaved={(saved, mode) => {
          setExpenseModal({ open: false, mode: 'create', expense: null });
          showToast({
            title: mode === 'create' ? 'Draft expense recorded' : 'Expense updated',
            description: `${saved.expenseNumber} · ${formatCurrency(saved.amount)}`,
            variant: 'success',
          });
          void fetchAll({ showSpinner: true });
        }}
      />

      <FinancialTransactionModal
        open={txModal.open}
        initialMode={txModal.mode}
        accounts={accounts}
        onClose={() => setTxModal({ open: false, mode: 'income' })}
        onRecorded={(tx, mode) => {
          setTxModal({ open: false, mode: 'income' });
          showToast({
            title: `Recorded ${mode}`,
            description: `${tx.transactionNumber} · ${formatCurrency(tx.amount)}`,
            variant: 'success',
          });
          void fetchAll({ showSpinner: true });
        }}
      />

      <ConfirmDialog
        open={Boolean(confirmAction)}
        onClose={() => setConfirmAction(null)}
        onConfirm={() => void executeConfirmAction()}
        title={
          confirmAction?.type === 'post-expense'
            ? 'Post Expense'
            : confirmAction?.type === 'post-je'
              ? 'Post Journal Entry'
              : 'Reverse Journal Entry'
        }
        confirmLabel={confirmAction?.type === 'reverse-je' ? 'Create Reversal' : 'Post'}
        variant={confirmAction?.type === 'reverse-je' ? 'danger' : 'warning'}
        isLoading={acting}
        description={
          <p>
            Proceed with{' '}
            <strong className="font-mono">{confirmAction?.label}</strong>? Posted records update
            account balances atomically.
          </p>
        }
      />
    </div>
  );
}
