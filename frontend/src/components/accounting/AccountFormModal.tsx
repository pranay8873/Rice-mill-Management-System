import { useEffect, useState, type FormEvent } from 'react';
import { createAccount, updateAccount } from '../../api/accountingApi';
import { normalizeApiError } from '../../lib/errors';
import {
  ACCOUNT_TYPES,
  ACCOUNT_TYPE_LABELS,
  type Account,
  type AccountType,
} from '../../types/accounting';
import { Alert } from '../ui/Alert';
import { Button } from '../ui/Button';
import { Input } from '../ui/Input';
import { Modal } from '../ui/Modal';

interface AccountFormModalProps {
  open: boolean;
  mode: 'create' | 'edit';
  account: Account | null;
  onClose: () => void;
  onSaved: (account: Account, mode: 'create' | 'edit') => void;
}

const selectClasses =
  'block h-10.5 w-full rounded-lg border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

export function AccountFormModal({
  open,
  mode,
  account,
  onClose,
  onSaved,
}: AccountFormModalProps) {
  const [accountCode, setAccountCode] = useState('');
  const [accountName, setAccountName] = useState('');
  const [accountType, setAccountType] = useState<AccountType>('ASSET');
  const [description, setDescription] = useState('');
  const [balanceInput, setBalanceInput] = useState('0');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!open) return;
    if (mode === 'edit' && account) {
      setAccountCode(account.accountCode);
      setAccountName(account.accountName);
      setAccountType(account.accountType);
      setDescription(account.description ?? '');
      setBalanceInput(
        account.currentBalance !== null && account.currentBalance !== undefined
          ? String(account.currentBalance)
          : '',
      );
    } else {
      setAccountCode('');
      setAccountName('');
      setAccountType('ASSET');
      setDescription('');
      setBalanceInput('0');
    }
    setError(null);
    setSubmitting(false);
  }, [open, mode, account]);

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (submitting) return;
    setError(null);

    if (mode === 'create' && !accountCode.trim()) {
      setError('Account code is required.');
      return;
    }
    if (!accountName.trim()) {
      setError('Account name is required.');
      return;
    }
    const parsedBalance =
      balanceInput.trim() !== '' ? Number.parseFloat(balanceInput.trim()) : undefined;
    if (mode === 'edit' && (parsedBalance === undefined || !Number.isFinite(parsedBalance))) {
      setError('Current balance is required on edit (backend overwrites balance if omitted).');
      return;
    }
    if (parsedBalance !== undefined && !Number.isFinite(parsedBalance)) {
      setError('Enter a valid numeric balance.');
      return;
    }

    setSubmitting(true);
    try {
      const saved =
        mode === 'edit' && account
          ? await updateAccount(account.id, {
              accountName: accountName.trim(),
              accountType,
              description: description.trim(),
              ...(parsedBalance !== undefined ? { currentBalance: parsedBalance } : {}),
            })
          : await createAccount({
              accountCode: accountCode.trim().toUpperCase(),
              accountName: accountName.trim(),
              accountType,
              ...(description.trim() ? { description: description.trim() } : {}),
              ...(parsedBalance !== undefined ? { openingBalance: parsedBalance } : {}),
            });
      onSaved(saved, mode);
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
      title={mode === 'create' ? 'Create Account' : `Edit Account — ${account?.accountCode ?? ''}`}
      subtitle={
        mode === 'create'
          ? 'Add an account to the Chart of Accounts.'
          : 'Account code is immutable once created.'
      }
      footer={
        <>
          <Button variant="outline" size="md" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="account-form"
            variant="primary"
            size="md"
            isLoading={submitting}
          >
            {mode === 'create' ? 'Create Account' : 'Save Changes'}
          </Button>
        </>
      }
    >
      <form id="account-form" onSubmit={(e) => void handleSubmit(e)} className="space-y-4">
        {error && <Alert variant="error">{error}</Alert>}

        <div className="grid gap-4 sm:grid-cols-2">
          <Input
            label="Account Code *"
            placeholder="e.g. CASH-002"
            value={accountCode}
            onChange={(e) => setAccountCode(e.target.value.toUpperCase())}
            maxLength={20}
            disabled={mode === 'edit'}
            autoFocus={mode === 'create'}
          />
          <div className="space-y-1.5">
            <label
              htmlFor="acct-type"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Account Type *
            </label>
            <select
              id="acct-type"
              value={accountType}
              onChange={(e) => setAccountType(e.target.value as AccountType)}
              className={selectClasses}
            >
              {ACCOUNT_TYPES.map((t) => (
                <option key={t} value={t}>
                  {ACCOUNT_TYPE_LABELS[t]}
                </option>
              ))}
            </select>
          </div>
        </div>

        <Input
          label="Account Name *"
          placeholder="e.g. Petty Cash"
          value={accountName}
          onChange={(e) => setAccountName(e.target.value)}
          maxLength={100}
          autoFocus={mode === 'edit'}
        />

        <Input
          label={mode === 'create' ? 'Opening Balance (INR)' : 'Current Balance Override (INR)'}
          type="number"
          step="0.01"
          value={balanceInput}
          onChange={(e) => setBalanceInput(e.target.value)}
          hint={
            mode === 'edit'
              ? 'Required on edit to prevent backend from resetting balance to null.'
              : 'Initial balance for this account.'
          }
        />

        <div className="space-y-1.5">
          <label
            htmlFor="acct-desc"
            className="block text-xs font-semibold tracking-wide text-ink-secondary"
          >
            Description (optional)
          </label>
          <textarea
            id="acct-desc"
            rows={2}
            maxLength={500}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="block w-full rounded-lg border border-line-strong bg-white px-3.5 py-2 text-sm text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
          />
        </div>
      </form>
    </Modal>
  );
}
