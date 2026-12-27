import { Badge } from '../ui/Badge';
import { PAYMENT_STATUS_LABELS, type PaymentStatus } from '../../types/procurement';

const variantMap: Record<PaymentStatus, 'success' | 'warning' | 'danger'> = {
  PAID: 'success',
  PARTIALLY_PAID: 'warning',
  UNPAID: 'danger',
};

export function PaymentStatusBadge({ status }: { status: PaymentStatus }) {
  return <Badge variant={variantMap[status]}>{PAYMENT_STATUS_LABELS[status] ?? status}</Badge>;
}
