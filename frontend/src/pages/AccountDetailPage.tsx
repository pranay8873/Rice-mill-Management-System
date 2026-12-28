import { useCallback, useEffect, useMemo, useState } from 'react';
import axios from 'axios';
import { ArrowLeft, BookOpen, History, Pencil, RefreshCw, Trash2 } from 'lucide-react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  deactivateAccount,
  getAccountById,
  getPostedJournalEntries,
  getTransactionsByAccount,
} from '../api/accountingApi';
import {
  AccountTypeBadge,
  AccountingTxTypeBadge,
  PaymentMethodBadge,
} from '../components/accounting/AccountingBadges';
import { AccountFormModal } from '../components/accounting/AccountFormModal';
import { Alert } from '../components/ui/Alert';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card, CardHeader } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatCurrency, formatDateTime } from '../lib/format';
import {
  isDebitNormalAccount,
  type Account,
  type FinancialTransaction,
  type JournalEntry,
} from '../types/accounting';

interface LedgerRow {
  key: string;
  journalEntryId: number;
  journalNumber: string;
  transactionDate: string;
  description: string | null;
  debit: number;
  credit: number;
  runningBalance: number;
}

export default function AccountDetailPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'ACCOUNTANT']);

  const [account, setAccount] = useState<Account | null>(null);
  const [postedEntries, setPostedEntries] = useState<JournalEntry[]>([]);
  const [transactions, setTransactions] = useState<FinancialTransaction[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [isNotFound, setIsNotFound] = useState(false);

  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [editOpen, setEditOpen] = useState(false);
  const [deactivateOpen, setDeactivateOpen] = useState(false);
  const [deactivating, setDeactivating] = useState(false);

  const loadDetails = useCallback(async (signal?: AbortSignal) => {
    if (!id || !/^\d+$/.test(id)) {
      setIsNotFound(true);
      setError('Invalid account ID.');
      setLoading(false);
      return;
    }

    setLoading(true);
    setError(null);
    setIsNotFound(false);

    try {
      const acct = await getAccountById(id, signal);
      if (signal?.aborted) return;
      setAccount(acct);

      const [entries, txs] = await Promise.all([
        getPostedJournalEntries(signal).catch(() => []),
        getTransactionsByAccount(id, signal).catch(() => []),
      ]);
      if (!signal?.aborted) {
        setPostedEntries(entries);
        setTransactions(txs);
      }
    } catch (err) {
      if (axios.isCancel(err) || signal?.aborted) return;
      const norm = normalizeApiError(err);
      setIsNotFound(norm.status === 404);
      setError(norm.message);
    } finally {
      if (!signal?.aborted) setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    const controller = new AbortController();
    void loadDetails(controller.signal);
    return () => controller.abort();
  }, [loadDetails]);

  const dateInvalid = Boolean(startDate && endDate && startDate > endDate);

  // Build General Ledger rows from posted journal entries in chronological order for accurate running balance
  const ledgerRows = useMemo<LedgerRow[]>(() => {
    if (!account) return [];
    const debitNormal = isDebitNormalAccount(account.accountType);
    const matches: Omit<LedgerRow, 'runningBalance'>[] = [];

    for (const entry of postedEntries) {
      for (const line of entry.lines ?? []) {
        if (line.accountId !== account.id) continue;
        matches.push({
          key: `${entry.id}-${line.id}`,
          journalEntryId: entry.id,
          journalNumber: entry.journalNumber,
          transactionDate: entry.transactionDate,
          description: entry.description,
          debit: Number(line.debitAmount ?? 0),
          credit: Number(line.creditAmount ?? 0),
        });
      }
    }

    matches.sort((a, b) => a.transactionDate.localeCompare(b.transactionDate) || a.journalEntryId - b.journalEntryId);

    let running = Number(account.openingBalance ?? 0);
    const computed = matches.map((row) => {
      running += debitNormal ? row.debit - row.credit : row.credit - row.debit;
      return {
        ...row,
        runningBalance: Math.round((running + Number.EPSILON) * 100) / 100,
      };
    });

    if (dateInvalid) return [];
    return computed.filter((row) => {
      const datePart = row.transactionDate.slice(0, 10);
      if (startDate && datePart < startDate) return false;
      if (endDate && datePart > endDate) return false;
      return true;
    });
  }, [account, postedEntries, startDate, endDate, dateInvalid]);

  const filteredTxs = useMemo(() => {
    if (dateInvalid) return [];
    return transactions.filter((tx) => {
      const datePart = tx.transactionDate.slice(0, 10);
      if (startDate && datePart < startDate) return false;
      if (endDate && datePart > endDate) return false;
      return true;
    });
  }, [transactions, startDate, endDate, dateInvalid]);

  const ledgerTotals = useMemo(() => {
    let debit = 0;
    let credit = 0;
    for (const r of ledgerRows) {
      debit += r.debit;
      credit += r.credit;
    }
    return { debit, credit };
  }, [ledgerRows]);

  async function handleDeactivate() {
    if (!account || deactivating) return;
    setDeactivating(true);
    try {
      await deactivateAccount(account.id);
      showToast({
        title: 'Account deactivated',
        description: `${account.accountCode} · ${account.accountName}`,
        variant: 'info',
      });
      navigate('/accounting?tab=accounts');
    } catch (err) {
      showToast({
        title: 'Deactivation failed',
        description: normalizeApiError(err).message,
        variant: 'error',
      });
    } finally {
      setDeactivating(false);
      setDeactivateOpen(false);
    }
  }

  if (loading) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-10 w-64" />
        <Skeleton className="h-32 w-full" />
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  if (error || !account) {
    return (
      <div className="space-y-4">
        <Link to="/accounting?tab=accounts">
          <Button variant="outline" size="sm">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Chart of Accounts
          </Button>
        </Link>
        <Card className="p-6">
          <ErrorState
            title={isNotFound ? 'Account not found' : 'Could not load account'}
            message={error ?? 'Account details unavailable.'}
            onRetry={isNotFound ? undefined : () => void loadDetails()}
          />
        </Card>
      </div>
    );
  }

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <Link
            to="/accounting?tab=accounts"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-ink-muted hover:text-brand"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Chart of Accounts
          </Link>
          <div className="mt-2 flex flex-wrap items-center gap-2.5">
            <h1 className="text-2xl font-bold tracking-tight text-ink">{account.accountName}</h1>
            <span className="rounded-lg border border-line bg-surface-subtle px-2 py-0.5 font-mono text-xs font-semibold text-ink-secondary">
              {account.accountCode}
            </span>
            <AccountTypeBadge type={account.accountType} />
            <Badge variant={account.isActive ? 'success' : 'danger'}>
              {account.isActive ? 'Active' : 'Inactive'}
            </Badge>
          </div>
          {account.description && (
            <p className="mt-1 text-sm text-ink-secondary">{account.description}</p>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => void loadDetails()}>
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && (
            <Button variant="outline" size="sm" onClick={() => setEditOpen(true)}>
              <Pencil className="h-3.5 w-3.5" />
              Edit
            </Button>
          )}
          {canWrite && account.isActive && (
            <Button variant="danger" size="sm" onClick={() => setDeactivateOpen(true)}>
              <Trash2 className="h-3.5 w-3.5" />
              Deactivate
            </Button>
          )}
        </div>
      </div>

      {/* KPI Cards */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Opening Balance
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatCurrency(account.openingBalance ?? 0)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">
            Normal side: {isDebitNormalAccount(account.accountType) ? 'Debit' : 'Credit'}
          </p>
        </Card>
        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Current Balance
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-brand">
            {formatCurrency(account.currentBalance ?? 0)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">Server-maintained balance</p>
        </Card>
        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Ledger Debits (Filtered)
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatCurrency(ledgerTotals.debit)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">{ledgerRows.length} posted line(s)</p>
        </Card>
        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Ledger Credits (Filtered)
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatCurrency(ledgerTotals.credit)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">Updated {formatDateTime(account.updatedAt)}</p>
        </Card>
      </div>

      {/* Date Filter */}
      <Card className="p-4">
        <div className="flex flex-wrap items-center gap-3 text-xs">
          <span className="font-semibold text-ink-secondary">Ledger Date Range:</span>
          <input
            type="date"
            aria-label="Start date"
            value={startDate}
            onChange={(e) => setStartDate(e.target.value)}
            className="h-9 rounded-lg border border-line-strong bg-white px-2.5 text-xs text-ink"
          />
          <span className="text-ink-muted">to</span>
          <input
            type="date"
            aria-label="End date"
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
            className="h-9 rounded-lg border border-line-strong bg-white px-2.5 text-xs text-ink"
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
              Clear
            </Button>
          )}
          <span className="ml-auto text-[11px] text-ink-muted">
            Running balance starts from account opening balance using posted journal lines.
          </span>
        </div>
        {dateInvalid && (
          <div className="mt-3">
            <Alert variant="warning">Start date cannot be after end date.</Alert>
          </div>
        )}
      </Card>

      {/* General Ledger (Posted Journal Lines) */}
      <Card>
        <CardHeader
          title="General Ledger — Posted Journal Entry Lines"
          subtitle="Built from GET /api/v1/accounting/journal-entries/posted (no dedicated server GL endpoint exists)."
        />
        {ledgerRows.length === 0 ? (
          <EmptyState
            icon={BookOpen}
            title="No posted journal lines for this account"
            description="Posted journal entries affecting this account will appear here."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[780px] border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                  <th className="px-5 py-3">Date</th>
                  <th className="px-4 py-3">Journal #</th>
                  <th className="px-4 py-3">Description</th>
                  <th className="px-4 py-3 text-right">Debit</th>
                  <th className="px-4 py-3 text-right">Credit</th>
                  <th className="px-5 py-3 text-right">Running Balance</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {ledgerRows.map((row) => (
                  <tr key={row.key} className="hover:bg-surface-subtle/70">
                    <td className="px-5 py-3 text-xs whitespace-nowrap text-ink-secondary">
                      {formatDateTime(row.transactionDate)}
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap">
                      <Link
                        to={`/accounting/journal-entries/${row.journalEntryId}`}
                        className="font-mono text-xs font-semibold text-brand hover:underline"
                      >
                        {row.journalNumber}
                      </Link>
                    </td>
                    <td className="px-4 py-3 text-xs text-ink-secondary">
                      {row.description || '—'}
                    </td>
                    <td className="px-4 py-3 text-right text-xs whitespace-nowrap tabular-nums text-ink">
                      {row.debit > 0 ? formatCurrency(row.debit) : '—'}
                    </td>
                    <td className="px-4 py-3 text-right text-xs whitespace-nowrap tabular-nums text-ink">
                      {row.credit > 0 ? formatCurrency(row.credit) : '—'}
                    </td>
                    <td className="px-5 py-3 text-right text-xs font-bold whitespace-nowrap tabular-nums text-ink">
                      {formatCurrency(row.runningBalance)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      {/* Financial Transactions for Account */}
      <Card>
        <CardHeader
          title="Direct Financial Transactions"
          subtitle="From GET /api/v1/accounting/transactions/account/{id}."
        />
        {filteredTxs.length === 0 ? (
          <EmptyState
            icon={History}
            title="No direct financial transactions"
            description="Income, expense, or transfer entries recorded directly against this account appear here."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[720px] border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                  <th className="px-5 py-3">Date</th>
                  <th className="px-4 py-3">Txn #</th>
                  <th className="px-4 py-3">Type</th>
                  <th className="px-4 py-3">Method</th>
                  <th className="px-4 py-3">Description</th>
                  <th className="px-5 py-3 text-right">Amount</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {filteredTxs.map((tx) => (
                  <tr key={tx.id} className="hover:bg-surface-subtle/70">
                    <td className="px-5 py-3 text-xs whitespace-nowrap text-ink-secondary">
                      {formatDateTime(tx.transactionDate)}
                    </td>
                    <td className="px-4 py-3 font-mono text-xs text-ink">
                      {tx.transactionNumber}
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap">
                      <AccountingTxTypeBadge type={tx.transactionType} />
                    </td>
                    <td className="px-4 py-3 whitespace-nowrap">
                      <PaymentMethodBadge method={tx.paymentMethod} />
                    </td>
                    <td className="px-4 py-3 text-xs text-ink-secondary">
                      {tx.description || '—'}
                    </td>
                    <td className="px-5 py-3 text-right text-xs font-bold whitespace-nowrap tabular-nums text-ink">
                      {formatCurrency(tx.amount)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      <AccountFormModal
        open={editOpen}
        mode="edit"
        account={account}
        onClose={() => setEditOpen(false)}
        onSaved={(saved) => {
          setEditOpen(false);
          setAccount(saved);
          showToast({
            title: 'Account updated',
            description: `${saved.accountCode} · ${saved.accountName}`,
            variant: 'success',
          });
          void loadDetails();
        }}
      />

      <ConfirmDialog
        open={deactivateOpen}
        onClose={() => setDeactivateOpen(false)}
        onConfirm={() => void handleDeactivate()}
        title="Deactivate Account"
        confirmLabel="Deactivate"
        isLoading={deactivating}
        description={
          <p>
            Deactivate <strong>{account.accountName}</strong> ({account.accountCode})? Historical
            journal entries remain intact. There is currently no backend reactivation endpoint.
          </p>
        }
      />
    </div>
  );
}
