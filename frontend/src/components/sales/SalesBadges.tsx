import {
  Ban,
  CheckCircle2,
  Clock,
  FileEdit,
  PackageCheck,
  RefreshCw,
} from 'lucide-react';
import {
  SALES_ORDER_STATUS_LABELS,
  SALES_PAYMENT_STATUS_LABELS,
  type SalesOrderStatus,
  type SalesPaymentStatus,
} from '../../types/sales';
import { Badge } from '../ui/Badge';

export function SalesOrderStatusBadge({ status }: { status: SalesOrderStatus }) {
  const variant =
    status === 'COMPLETED'
      ? 'success'
      : status === 'CONFIRMED'
        ? 'brand'
        : status === 'PROCESSING'
          ? 'info'
          : status === 'CANCELLED'
            ? 'danger'
            : 'neutral';

  const Icon =
    status === 'COMPLETED'
      ? CheckCircle2
      : status === 'CONFIRMED'
        ? PackageCheck
        : status === 'PROCESSING'
          ? RefreshCw
          : status === 'CANCELLED'
            ? Ban
            : FileEdit;

  return (
    <Badge variant={variant}>
      <Icon className="h-3 w-3" />
      {SALES_ORDER_STATUS_LABELS[status] ?? status}
    </Badge>
  );
}

export function SalesPaymentStatusBadge({ status }: { status: SalesPaymentStatus }) {
  const variant =
    status === 'PAID' ? 'success' : status === 'PARTIALLY_PAID' ? 'warning' : 'danger';
  return (
    <Badge variant={variant}>
      {status === 'PARTIALLY_PAID' && <Clock className="h-3 w-3" />}
      {SALES_PAYMENT_STATUS_LABELS[status] ?? status}
    </Badge>
  );
}

export function StockDeductedBadge({ deducted }: { deducted: boolean }) {
  return deducted ? (
    <Badge variant="brand">Stock Deducted</Badge>
  ) : (
    <Badge variant="neutral">Not Deducted</Badge>
  );
}
