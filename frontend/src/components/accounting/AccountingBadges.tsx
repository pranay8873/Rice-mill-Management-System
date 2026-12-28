import {
  ACCOUNT_TYPE_LABELS,
  ACCOUNTING_TRANSACTION_TYPE_LABELS,
  EXPENSE_CATEGORY_LABELS,
  PAYMENT_METHOD_LABELS,
  type AccountType,
  type AccountingTransactionType,
  type ExpenseCategory,
  type PaymentMethod,
} from '../../types/accounting';
import { Badge } from '../ui/Badge';

export function AccountTypeBadge({ type }: { type: AccountType }) {
  const variant =
    type === 'ASSET'
      ? 'brand'
      : type === 'LIABILITY'
        ? 'danger'
        : type === 'EQUITY'
          ? 'info'
          : type === 'INCOME'
            ? 'success'
            : 'warning';
  return <Badge variant={variant}>{ACCOUNT_TYPE_LABELS[type] ?? type}</Badge>;
}

export function JournalStatusBadge({
  status,
  reversed,
}: {
  status: string;
  reversed?: boolean;
}) {
  if (reversed) {
    return <Badge variant="danger">Reversed</Badge>;
  }
  return status === 'POSTED' ? (
    <Badge variant="success">Posted</Badge>
  ) : (
    <Badge variant="neutral">Draft</Badge>
  );
}

export function ExpenseCategoryBadge({ category }: { category: ExpenseCategory }) {
  return <Badge variant="grain">{EXPENSE_CATEGORY_LABELS[category] ?? category}</Badge>;
}

export function PaymentMethodBadge({ method }: { method: PaymentMethod | null }) {
  if (!method) return <span className="text-xs text-ink-muted">—</span>;
  return <Badge variant="neutral">{PAYMENT_METHOD_LABELS[method] ?? method}</Badge>;
}

export function AccountingTxTypeBadge({ type }: { type: AccountingTransactionType }) {
  const variant =
    type === 'INCOME'
      ? 'success'
      : type === 'EXPENSE'
        ? 'danger'
        : type === 'TRANSFER'
          ? 'info'
          : 'warning';
  return <Badge variant={variant}>{ACCOUNTING_TRANSACTION_TYPE_LABELS[type] ?? type}</Badge>;
}
