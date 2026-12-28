import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import { ArrowLeft, CheckCircle2, RefreshCw, RotateCcw } from 'lucide-react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import {
  getJournalEntryById,
  getJournalEntryReport,
  isJournalEntryBalanced,
  postJournalEntry,
  reverseJournalEntry,
} from '../api/accountingApi';
import { JournalStatusBadge } from '../components/accounting/AccountingBadges';
import { Alert } from '../components/ui/Alert';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { Skeleton } from '../components/ui/Feedback';
import { ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatCurrency, formatDateTime } from '../lib/format';
import { computeJournalEntryTotals, type JournalEntry } from '../types/accounting';

export default function JournalEntryDetailPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'ACCOUNTANT']);

  const [entry, setEntry] = useState<JournalEntry | null>(null);
  const [serverBalanced, setServerBalanced] = useState<boolean | null>(null);
  const [isReversed, setIsReversed] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [isNotFound, setIsNotFound] = useState(false);
  const [actionDialog, setActionDialog] = useState<'post' | 'reverse' | null>(null);
  const [acting, setActing] = useState(false);

  const loadEntry = useCallback(async (signal?: AbortSignal) => {
    if (!id || !/^\d+$/.test(id)) {
      setIsNotFound(true);
      setError('Invalid journal entry ID.');
      setLoading(false);
      return;
    }

    setLoading(true);
    setError(null);
    setIsNotFound(false);

    try {
      const [data, balanced, reportRows] = await Promise.all([
        getJournalEntryById(id, signal),
        isJournalEntryBalanced(id, signal).catch(() => null),
        getJournalEntryReport(undefined, undefined, signal).catch(() => []),
      ]);
      if (signal?.aborted) return;
      setEntry(data);
      setServerBalanced(balanced);
      const match = reportRows.find((r) => r.journalNumber === data.journalNumber);
      setIsReversed(match?.reversedFlag === 'REVERSED');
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
    void loadEntry(controller.signal);
    return () => controller.abort();
  }, [loadEntry]);

  async function handleAction() {
    if (!entry || !actionDialog || acting) return;
    setActing(true);
    try {
      if (actionDialog === 'post') {
        await postJournalEntry(entry.id);
        showToast({
          title: 'Journal entry posted',
          description: `${entry.journalNumber} posted to ledger.`,
          variant: 'success',
        });
        void loadEntry();
      } else {
        const reversal = await reverseJournalEntry(entry.id);
        showToast({
          title: 'Reversal created',
          description: `Reversal entry ${reversal.journalNumber} posted.`,
          variant: 'info',
        });
        navigate(`/accounting/journal-entries/${reversal.id}`);
      }
    } catch (err) {
      showToast({
        title: `Failed to ${actionDialog} entry`,
        description: normalizeApiError(err).message,
        variant: 'error',
      });
    } finally {
      setActing(false);
      setActionDialog(null);
    }
  }

  if (loading) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-10 w-64" />
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  if (error || !entry) {
    return (
      <div className="space-y-4">
        <Link to="/accounting?tab=journals">
          <Button variant="outline" size="sm">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Journal Entries
          </Button>
        </Link>
        <Card className="p-6">
          <ErrorState
            title={isNotFound ? 'Journal entry not found' : 'Could not load journal entry'}
            message={error ?? 'Entry could not be loaded.'}
            onRetry={isNotFound ? undefined : () => void loadEntry()}
          />
        </Card>
      </div>
    );
  }

  const totals = computeJournalEntryTotals(entry.lines);
  const balanced = serverBalanced ?? totals.isBalanced;
  const isReversalEntry = Boolean(entry.journalNumber?.startsWith('REV-'));

  return (
    <div className="animate-fade-in space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <Link
            to="/accounting?tab=journals"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-ink-muted hover:text-brand"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Journal Entries
          </Link>
          <div className="mt-2 flex flex-wrap items-center gap-2.5">
            <h1 className="font-mono text-2xl font-bold tracking-tight text-ink">
              {entry.journalNumber}
            </h1>
            <JournalStatusBadge status={entry.status} reversed={isReversed} />
            <Badge variant={balanced ? 'success' : 'danger'}>
              {balanced ? 'Balanced' : 'Unbalanced'}
            </Badge>
          </div>
          <p className="mt-1 text-sm text-ink-secondary">
            {entry.description || 'No description'} · {formatDateTime(entry.transactionDate)}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => void loadEntry()}>
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && entry.status === 'DRAFT' && (
            <Button
              variant="primary"
              size="sm"
              disabled={!balanced || (entry.lines?.length ?? 0) === 0}
              onClick={() => setActionDialog('post')}
            >
              <CheckCircle2 className="h-3.5 w-3.5" />
              Post Entry
            </Button>
          )}
          {canWrite && entry.status === 'POSTED' && !isReversed && !isReversalEntry && (
            <Button variant="danger" size="sm" onClick={() => setActionDialog('reverse')}>
              <RotateCcw className="h-3.5 w-3.5" />
              Reverse Entry
            </Button>
          )}
        </div>
      </div>

      {!balanced && (
        <Alert variant="warning" title="Entry is unbalanced">
          Debits ({formatCurrency(totals.totalDebit)}) do not equal credits (
          {formatCurrency(totals.totalCredit)}). The backend refuses to post unbalanced entries.
        </Alert>
      )}

      <Card>
        <CardHeader title="Entry Metadata" />
        <CardBody>
          <dl className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4 text-sm">
            <div>
              <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                Reference Type
              </dt>
              <dd className="mt-1 font-medium text-ink">{entry.referenceType || '—'}</dd>
            </div>
            <div>
              <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                Reference ID
              </dt>
              <dd className="mt-1 font-mono font-medium text-ink">
                {entry.referenceId ?? '—'}
              </dd>
            </div>
            <div>
              <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                Transaction Date
              </dt>
              <dd className="mt-1 font-medium text-ink">
                {formatDateTime(entry.transactionDate)}
              </dd>
            </div>
            <div>
              <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                Created At
              </dt>
              <dd className="mt-1 font-medium text-ink">{formatDateTime(entry.createdAt)}</dd>
            </div>
          </dl>
        </CardBody>
      </Card>

      <Card>
        <CardHeader
          title="Debit & Credit Lines"
          subtitle={`${entry.lines?.length ?? 0} line(s)`}
        />
        <div className="overflow-x-auto">
          <table className="w-full min-w-[640px] border-collapse text-left text-sm">
            <thead>
              <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                <th className="px-5 py-3">Account</th>
                <th className="px-4 py-3 text-right">Debit (INR)</th>
                <th className="px-5 py-3 text-right">Credit (INR)</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {(entry.lines ?? []).length === 0 ? (
                <tr>
                  <td colSpan={3} className="px-5 py-8 text-center text-xs text-ink-muted">
                    No journal entry lines recorded. Note: the backend does not expose a line-item
                    creation endpoint for manual drafts.
                  </td>
                </tr>
              ) : (
                entry.lines.map((line) => (
                  <tr key={line.id} className="hover:bg-surface-subtle/70">
                    <td className="px-5 py-3.5">
                      <Link
                        to={`/accounting/accounts/${line.accountId}`}
                        className="font-semibold text-ink hover:text-brand"
                      >
                        {line.accountName}
                      </Link>
                      <div className="font-mono text-[11px] text-ink-muted">
                        {line.accountCode}
                      </div>
                    </td>
                    <td className="px-4 py-3.5 text-right tabular-nums text-ink">
                      {Number(line.debitAmount ?? 0) > 0 ? formatCurrency(line.debitAmount) : '—'}
                    </td>
                    <td className="px-5 py-3.5 text-right tabular-nums text-ink">
                      {Number(line.creditAmount ?? 0) > 0 ? formatCurrency(line.creditAmount) : '—'}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
            <tfoot>
              <tr className="border-t-2 border-line bg-surface-subtle font-bold text-ink">
                <td className="px-5 py-3 text-xs uppercase">Totals</td>
                <td className="px-4 py-3 text-right tabular-nums">
                  {formatCurrency(totals.totalDebit)}
                </td>
                <td className="px-5 py-3 text-right tabular-nums">
                  {formatCurrency(totals.totalCredit)}
                </td>
              </tr>
            </tfoot>
          </table>
        </div>
      </Card>

      <ConfirmDialog
        open={Boolean(actionDialog)}
        onClose={() => setActionDialog(null)}
        onConfirm={() => void handleAction()}
        title={actionDialog === 'post' ? 'Post Journal Entry' : 'Reverse Journal Entry'}
        confirmLabel={actionDialog === 'post' ? 'Post Entry' : 'Create Reversal'}
        variant={actionDialog === 'reverse' ? 'danger' : 'warning'}
        isLoading={acting}
        description={
          actionDialog === 'post' ? (
            <p>
              Post <strong className="font-mono">{entry.journalNumber}</strong>? This updates account
              balances atomically and locks the entry as POSTED.
            </p>
          ) : (
            <p>
              Reverse <strong className="font-mono">{entry.journalNumber}</strong>? The backend
              creates and posts an equal and opposite reversing entry atomically.
            </p>
          )
        }
      />
    </div>
  );
}
