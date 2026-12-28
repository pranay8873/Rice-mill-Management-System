import { Building2, Store, Truck, User } from 'lucide-react';
import {
  CUSTOMER_TYPE_LABELS,
  type CustomerType,
  type SalesOrderStatus,
  type SalesPaymentStatus,
} from '../../types/customer';
import { Badge } from '../ui/Badge';

export function CustomerTypeBadge({ type }: { type: CustomerType }) {
  const variant =
    type === 'WHOLESALE'
      ? 'brand'
      : type === 'DISTRIBUTOR'
        ? 'grain'
        : type === 'RETAIL'
          ? 'info'
          : 'neutral';

  const Icon =
    type === 'WHOLESALE'
      ? Building2
      : type === 'DISTRIBUTOR'
        ? Truck
        : type === 'RETAIL'
          ? Store
          : User;

  return (
    <Badge variant={variant}>
      <Icon className="h-3 w-3" />
      {CUSTOMER_TYPE_LABELS[type] ?? type}
    </Badge>
  );
}

export function CustomerStatusBadge({ active }: { active: boolean }) {
  return active ? (
    <Badge variant="success">Active</Badge>
  ) : (
    <Badge variant="danger">Inactive</Badge>
  );
}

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

  const label =
    status === 'DRAFT'
      ? 'Draft'
      : status === 'CONFIRMED'
        ? 'Confirmed'
        : status === 'PROCESSING'
          ? 'Processing'
          : status === 'COMPLETED'
            ? 'Completed'
            : status === 'CANCELLED'
              ? 'Cancelled'
              : status;

  return <Badge variant={variant}>{label}</Badge>;
}

export function SalesPaymentStatusBadge({ status }: { status: SalesPaymentStatus }) {
  const variant =
    status === 'PAID' ? 'success' : status === 'PARTIALLY_PAID' ? 'warning' : 'danger';
  const label =
    status === 'PAID' ? 'Paid' : status === 'PARTIALLY_PAID' ? 'Partially Paid' : 'Unpaid';
  return <Badge variant={variant}>{label}</Badge>;
}
