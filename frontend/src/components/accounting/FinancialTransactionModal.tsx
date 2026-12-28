import { useEffect, useState, type FormEvent } from 'react';
import {
  recordExpenseTransaction,
  recordIncomeTransaction,
  recordTransferTransaction,
} from '../../api/accountingApi';
import { normalizeApiError } from '../../lib/errors';
import { formatCurrency } from '../../lib/format';
import {
  PAYMENT_METHODS,
  PAYMENT_METHOD_LABELS,
  type Account,
  type FinancialTransaction,
  type PaymentMethod,
} from '../../types/accounting';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

export type FinancialEntryMode = 'income' | 'expense' | 'transfer';

interface FinancialTransactionModalProps {
  open: boolean;
  initialMode?: FinancialEntryMode;
  accounts: Account[];
  onClose: () => void;
  onRecorded: (tx: FinancialTransaction, mode: FinancialEntryMode) => void;
}

const selectClasses =
  'block h-10.5 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

export function FinancialTransactionModal({
  open,
  initialMode = 'income',
  accounts,
  onClose,
  onRecorded,
}: FinancialTransactionModalProps) {
  const [mode, setMode] = useState<FinancialEntryMode>(initialMode);
  const [accountId, setAccountId] = useState('');
  const [toAccountId, setToAccountId] = useState('');
  const [amount, setAmount] = useState('');
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>('CASH');
  const [description, setDescription] = useState('');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const activeAccounts = accounts.filter((a) => a.isActive);

  useEffect(() => {
    if (!open) return;
    setMode(initialMode);
    setAccountId('');
    setToAccountId('');
    setAmount('');
    setPaymentMethod('CASH');
    setDescription('');
    setNotes('');
    setError(null);
    setSubmitting(false);
  }, [open, initialMode]);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (submitting) return;
    setError(null);

    const parsedAmount = Number.parseFloat(amount.trim());
    if (!Number.isFinite(parsedAmount) || parsedAmount <= 0) {
      setError('Amount must be greater than zero.');
      return;
    }
    if (!accountId) {
      setError(mode === 'transfer' ? 'Select a source account.' : 'Select an account.');
      return;
    }
    if (mode === 'transfer') {
      if (!toAccountId) {
        setError('Select a destination account.');
        return;
      }
      if (accountId === toAccountId) {
        setError('Source and destination accounts must be different.');
        return;
      }
    } else if (!description.trim()) {
      setError('Description is required.');
      return;
    }

    const rounded = Math.round((parsedAmount + Number.EPSILON) * 100) / 100;
    setSubmitting(true);
    try {
      let result: FinancialTransaction;
      if (mode === 'income') {
        result = await recordIncomeTransaction({
          accountId: Number.parseInt(accountId, 10),
          amount: rounded,
          description: description.trim(),
          paymentMethod,
          ...(notes.trim() ? { notes: notes.trim() } : {}),
        });
      } else if (mode === 'expense') {
        result = await recordExpenseTransaction({
          accountId: Number.parseInt(accountId, 10),
          amount: rounded,
          description: description.trim(),
          paymentMethod,
          ...(notes.trim() ? { notes: notes.trim() } : {}),
        });
      } else {
        result = await recordTransferTransaction({
          fromAccountId: Number.parseInt(accountId, 10),
          toAccountId: Number.parseInt(toAccountId, 10),
          amount: rounded,
          paymentMethod,
          ...(description.trim() ? { description: description.trim() } : {}),
          ...(notes.trim() ? { notes: notes.trim() } : {}),
        });
      }
      onRecorded(result, mode);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      size="md"
      disableClose={submitting}
      title={
        mode === 'income'
          ? 'Record Income Transaction'
          : mode === 'expense'
            ? 'Record Expense Transaction'
            : 'Record Account Transfer'
      }
      subtitle="Posts a financial transaction directly through the backend accounting service."
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="fin-tx-form"
            variant="primary"
            size="md"
            isLoading={submitting}
          >
            Record {mode === 'income' ? 'Income' : mode === 'expense' ? 'Expense' : 'Transfer'}
          </Button>
        </>
      }
    >
      <div className="space-y-4">
        <div className="grid grid-cols-3 gap-1.5 rounded-xl border border-line bg-canvas p-1">
          {(['income', 'expense', 'transfer'] as FinancialEntryMode[]).map((tab) => (
            <button
              key={tab}
              type="button"
              onClick={() => {
                setMode(tab);
                setError(null);
              }}
              className={[
                'cursor-pointer rounded-lg px-2 py-2 text-xs font-semibold capitalize transition-all',
                mode === tab ? 'bg-white text-ink shadow-xs' : 'text-ink-muted hover:text-ink',
              ].join(' ')}
            >
              {tab}
            </button>
          ))}
        </div>

        <form id="fin-tx-form" onSubmit={(e) => void handleSubmit(e)} className="space-y-4">
          {error && <Alert variant="error">{error}</Alert>}

          <div className="space-y-1.5">
            <label
              htmlFor="tx-acct"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              {mode === 'transfer' ? 'From Account *' : 'Account *'}
            </label>
            <select
              id="tx-acct"
              value={accountId}
              onChange={(e) => setAccountId(e.target.value)}
              className={selectClasses}
            >
              <option value="">Select active account…</option>
              {activeAccounts.map((a) => (
                <option key={a.id} value={String(a.id)}>
                  {a.accountCode} — {a.accountName} ({formatCurrency(a.currentBalance)})
                </option>
              ))}
            </select>
          </div>

          {mode === 'transfer' && (
            <div className="space-y-1.5">
              <label
                htmlFor="tx-to-acct"
                className="block text-xs font-semibold tracking-wide text-ink-secondary"
              >
                To Account *
              </label>
              <select
                id="tx-to-acct"
                value={toAccountId}
                onChange={(e) => setToAccountId(e.target.value)}
                className={selectClasses}
              >
                <option value="">Select destination account…</option>
                {activeAccounts
                  .filter((a) => String(a.id) !== accountId)
                  .map((a) => (
                    <option key={a.id} value={String(a.id)}>
                      {a.accountCode} — {a.accountName} ({formatCurrency(a.currentBalance)})
                    </option>
                  ))}
              </select>
            </div>
          )}

          <div className="grid gap-4 sm:grid-cols-2">
            <Input
              label="Amount (INR) *"
              type="number"
              step="0.01"
              min="0.01"
              placeholder="0.00"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
            />
            <div className="space-y-1.5">
              <label
                htmlFor="tx-method"
                className="block text-xs font-semibold tracking-wide text-ink-secondary"
              >
                Payment Method
              </label>
              <select
                id="tx-method"
                value={paymentMethod}
                onChange={(e) => setPaymentMethod(e.target.value as PaymentMethod)}
                className={selectClasses}
              >
                {PAYMENT_METHODS.map((m) => (
                  <option key={m} value={m}>
                    {PAYMENT_METHOD_LABELS[m]}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <Input
            label={mode === 'transfer' ? 'Description (optional)' : 'Description *'}
            placeholder="Transaction purpose"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            maxLength={500}
          />

          <div className="space-y-1.5">
            <label
              htmlFor="tx-notes"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Notes (optional)
            </label>
            <textarea
              id="tx-notes"
              rows={2}
              maxLength={500}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              className="block w-full rounded-lg border border-line-strong bg-white px-3.5 py-2 text-sm text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
            />
          </div>
        </form>
      </div>
    </Modal>
  );
}
