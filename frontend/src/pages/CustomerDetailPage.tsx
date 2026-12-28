import { useCallback, useEffect, useMemo, useState } from 'react';
import axios from 'axios';
import {
  ArrowLeft,
  CreditCard,
  Mail,
  MapPin,
  Pencil,
  Phone,
  RefreshCw,
  ShoppingCart,
  UserMinus,
} from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import {
  getCustomerAccountSummary,
  getCustomerById,
  getCustomerSalesOrders,
} from '../api/customerApi';
import {
  CustomerStatusBadge,
  CustomerTypeBadge,
  SalesOrderStatusBadge,
  SalesPaymentStatusBadge,
} from '../components/customers/CustomerBadges';
import { CustomerFormModal } from '../components/customers/CustomerFormModal';
import { DeactivateCustomerDialog } from '../components/customers/DeactivateCustomerDialog';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatCount, formatCurrency, formatDateOnly, formatDateTime } from '../lib/format';
import {
  formatCustomerAddress,
  type Customer,
  type CustomerAccountSummary,
  type CustomerSalesOrder,
} from '../types/customer';

function DetailField({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">{label}</dt>
      <dd className="mt-1 text-sm font-medium text-ink">{value}</dd>
    </div>
  );
}

export default function CustomerDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [customer, setCustomer] = useState<Customer | null>(null);
  const [accountSummary, setAccountSummary] = useState<CustomerAccountSummary | null>(null);
  const [orders, setOrders] = useState<CustomerSalesOrder[]>([]);
  const [ordersError, setOrdersError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [isNotFound, setIsNotFound] = useState(false);

  const [editOpen, setEditOpen] = useState(false);
  const [deactivateOpen, setDeactivateOpen] = useState(false);

  const loadDetails = useCallback(async (signal?: AbortSignal) => {
    if (!id || !/^\d+$/.test(id)) {
      setIsNotFound(true);
      setError('The requested customer ID is invalid.');
      setLoading(false);
      return;
    }

    setLoading(true);
    setError(null);
    setOrdersError(null);
    setIsNotFound(false);

    try {
      const custData = await getCustomerById(id, signal);
      if (signal?.aborted) return;
      setCustomer(custData);

      const [accountRes, ordersRes] = await Promise.allSettled([
        getCustomerAccountSummary(id, signal),
        getCustomerSalesOrders(id, signal),
      ]);

      if (!signal?.aborted) {
        setAccountSummary(accountRes.status === 'fulfilled' ? accountRes.value : null);
        if (ordersRes.status === 'fulfilled') {
          setOrders(ordersRes.value);
        } else {
          setOrders([]);
          setOrdersError(normalizeApiError(ordersRes.reason).message);
        }
      }
    } catch (err) {
      if (axios.isCancel(err) || signal?.aborted) return;
      const normalized = normalizeApiError(err);
      setIsNotFound(normalized.status === 404);
      setError(normalized.message);
    } finally {
      if (!signal?.aborted) setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    const controller = new AbortController();
    void loadDetails(controller.signal);
    return () => controller.abort();
  }, [loadDetails]);

  const orderStats = useMemo(() => {
    let totalBilled = 0;
    let totalPaid = 0;
    let activeOrderCount = 0;

    for (const o of orders) {
      if (o.orderStatus !== 'CANCELLED' && o.orderStatus !== 'DRAFT') {
        totalBilled += Number(o.totalAmount ?? 0);
        totalPaid += Number(o.paidAmount ?? 0);
        activeOrderCount += 1;
      }
    }

    return { totalBilled, totalPaid, activeOrderCount, allCount: orders.length };
  }, [orders]);

  if (loading) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-10 w-64" />
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {Array.from({ length: 4 }).map((_, i) => (
            <Skeleton key={i} className="h-24 w-full" />
          ))}
        </div>
        <Skeleton className="h-64 w-full" />
      </div>
    );
  }

  if (error || !customer) {
    return (
      <div className="space-y-4">
        <Link to="/customers">
          <Button variant="outline" size="sm">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Customers
          </Button>
        </Link>
        <Card className="p-6">
          <ErrorState
            title={isNotFound ? 'Customer not found' : 'Unable to load customer'}
            message={error ?? 'The customer record could not be loaded.'}
            onRetry={isNotFound ? undefined : () => void loadDetails()}
          />
        </Card>
      </div>
    );
  }

  const creditLimit = accountSummary?.creditLimit ?? customer.creditLimit;
  const outstandingBalance = accountSummary?.outstandingBalance ?? customer.outstandingBalance;
  const availableCredit = accountSummary?.availableCredit ?? null;
  const creditUsagePct =
    creditLimit !== null &&
    creditLimit !== undefined &&
    creditLimit > 0 &&
    outstandingBalance !== null &&
    outstandingBalance !== undefined
      ? Math.min(100, (outstandingBalance / creditLimit) * 100)
      : 0;

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <Link
            to="/customers"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-ink-muted hover:text-brand"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Customers
          </Link>
          <div className="mt-2 flex flex-wrap items-center gap-2.5">
            <h1 className="text-2xl font-bold tracking-tight text-ink">{customer.customerName}</h1>
            <span className="rounded-lg border border-line bg-surface-subtle px-2 py-0.5 font-mono text-xs font-semibold text-ink-secondary">
              {customer.customerCode}
            </span>
            <CustomerTypeBadge type={customer.customerType} />
            <CustomerStatusBadge active={Boolean(customer.active)} />
          </div>
          <p className="mt-1 flex flex-wrap items-center gap-3 text-sm text-ink-secondary">
            <span className="inline-flex items-center gap-1">
              <Phone className="h-3.5 w-3.5 text-ink-muted" />
              {customer.phoneNumber}
            </span>
            {customer.email && (
              <span className="inline-flex items-center gap-1">
                <Mail className="h-3.5 w-3.5 text-ink-muted" />
                {customer.email}
              </span>
            )}
            {(customer.city || customer.state) && (
              <span className="inline-flex items-center gap-1">
                <MapPin className="h-3.5 w-3.5 text-ink-muted" />
                {[customer.city, customer.state].filter(Boolean).join(', ')}
              </span>
            )}
          </p>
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
          {canWrite && customer.active && (
            <Button variant="danger" size="sm" onClick={() => setDeactivateOpen(true)}>
              <UserMinus className="h-3.5 w-3.5" />
              Deactivate
            </Button>
          )}
        </div>
      </div>

      {!customer.active && (
        <Alert variant="warning" title="Inactive customer">
          This customer has been deactivated. Historical profile and sales records remain readable,
          but no new sales orders should be created until reactivated (reactivation API not yet
          available).
        </Alert>
      )}

      {/* Account Summary KPIs */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Credit Limit
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {creditLimit !== null && creditLimit !== undefined ? formatCurrency(creditLimit) : '—'}
          </p>
          {creditLimit !== null && creditLimit !== undefined && creditLimit > 0 && (
            <div className="mt-2.5 space-y-1">
              <div className="h-1.5 w-full overflow-hidden rounded-full bg-canvas">
                <div
                  className={`h-full rounded-full ${
                    creditUsagePct >= 90 ? 'bg-danger' : creditUsagePct >= 70 ? 'bg-amber-500' : 'bg-brand'
                  }`}
                  style={{ width: `${creditUsagePct}%` }}
                />
              </div>
              <p className="text-[11px] tabular-nums text-ink-muted">
                {creditUsagePct.toFixed(0)}% utilized
              </p>
            </div>
          )}
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Outstanding Balance
          </p>
          <p
            className={`mt-1 tabular-nums text-2xl font-bold ${
              outstandingBalance !== null && outstandingBalance !== undefined && outstandingBalance > 0
                ? 'text-danger'
                : 'text-success'
            }`}
          >
            {outstandingBalance !== null && outstandingBalance !== undefined
              ? formatCurrency(outstandingBalance)
              : '—'}
          </p>
          <p className="mt-1 text-xs text-ink-muted">From customer account summary</p>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Available Credit
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {availableCredit !== null && availableCredit !== undefined
              ? formatCurrency(availableCredit)
              : '—'}
          </p>
          <p className="mt-1 text-xs text-ink-muted">
            {accountSummary ? 'Credit limit − outstanding' : 'Summary endpoint unavailable'}
          </p>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Sales Orders
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatCount(orderStats.allCount)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">
            {orderStats.activeOrderCount} confirmed/completed · Paid {formatCurrency(orderStats.totalPaid)}
          </p>
        </Card>
      </div>

      {/* Profile & Address */}
      <div className="grid gap-6 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader title="Profile & Contact Information" />
          <CardBody>
            <dl className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
              <DetailField label="Customer Code" value={customer.customerCode} />
              <DetailField label="Customer Name" value={customer.customerName} />
              <DetailField label="Customer Type" value={customer.customerType} />
              <DetailField label="Primary Phone" value={customer.phoneNumber} />
              <DetailField
                label="Alternate Phone"
                value={customer.alternatePhoneNumber || '—'}
              />
              <DetailField label="Email" value={customer.email || '—'} />
              <DetailField label="GST Number" value={customer.gstNumber || '—'} />
              <DetailField label="Created At" value={formatDateTime(customer.createdAt)} />
              <DetailField label="Last Updated" value={formatDateTime(customer.updatedAt)} />
            </dl>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title="Address & Notes" />
          <CardBody className="space-y-4">
            <div>
              <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                Billing / Delivery Address
              </p>
              <p className="mt-1 text-sm leading-relaxed text-ink">
                {formatCustomerAddress(customer)}
              </p>
            </div>
            <div className="border-t border-line pt-3">
              <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                Notes
              </p>
              <p className="mt-1 text-sm leading-relaxed text-ink-secondary">
                {customer.notes?.trim() || 'No notes recorded.'}
              </p>
            </div>
          </CardBody>
        </Card>
      </div>

      {/* Sales Orders History */}
      <Card>
        <CardHeader
          title="Sales Order & Payment History"
          subtitle="Orders linked to this customer via GET /api/v1/sales/orders/customer/{id}. Standalone payment ledger endpoint is not yet provided by the backend."
          action={
            <div className="inline-flex items-center gap-2 text-xs text-ink-muted">
              <CreditCard className="h-3.5 w-3.5" />
              <span>
                Billed: <strong className="tabular-nums text-ink">{formatCurrency(orderStats.totalBilled)}</strong>
              </span>
            </div>
          }
        />

        {ordersError ? (
          <div className="p-5">
            <Alert variant="warning" title="Could not load sales orders">
              {ordersError}
            </Alert>
          </div>
        ) : orders.length === 0 ? (
          <EmptyState
            icon={ShoppingCart}
            title="No sales orders yet"
            description="Sales orders placed for this customer will appear here once created in the Sales module."
          />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full min-w-[820px] border-collapse text-left text-sm">
              <thead>
                <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                  <th className="px-5 py-3">Order #</th>
                  <th className="px-4 py-3">Order Date</th>
                  <th className="px-4 py-3">Delivery</th>
                  <th className="px-4 py-3">Order Status</th>
                  <th className="px-4 py-3">Payment Status</th>
                  <th className="px-4 py-3 text-right">Total</th>
                  <th className="px-4 py-3 text-right">Paid</th>
                  <th className="px-5 py-3 text-right">Outstanding</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {orders.map((order) => (
                  <tr key={order.id} className="hover:bg-surface-subtle/70">
                    <td className="px-5 py-3.5">
                      <span className="font-mono text-xs font-semibold text-ink">
                        {order.orderNumber}
                      </span>
                      <div className="mt-0.5 text-[11px] text-ink-muted">
                        {order.items?.length ?? 0}{' '}
                        {(order.items?.length ?? 0) === 1 ? 'item' : 'items'}
                        {order.stockDeducted ? ' · Stock deducted' : ''}
                      </div>
                    </td>
                    <td className="px-4 py-3.5 text-xs whitespace-nowrap text-ink-secondary">
                      {formatDateOnly(order.orderDate)}
                    </td>
                    <td className="px-4 py-3.5 text-xs whitespace-nowrap text-ink-secondary">
                      {order.deliveryDate ? formatDateOnly(order.deliveryDate) : '—'}
                    </td>
                    <td className="px-4 py-3.5 whitespace-nowrap">
                      <SalesOrderStatusBadge status={order.orderStatus} />
                    </td>
                    <td className="px-4 py-3.5 whitespace-nowrap">
                      <SalesPaymentStatusBadge status={order.paymentStatus} />
                    </td>
                    <td className="px-4 py-3.5 text-right text-xs font-semibold whitespace-nowrap tabular-nums text-ink">
                      {formatCurrency(order.totalAmount)}
                    </td>
                    <td className="px-4 py-3.5 text-right text-xs whitespace-nowrap tabular-nums text-success">
                      {formatCurrency(order.paidAmount)}
                    </td>
                    <td
                      className={`px-5 py-3.5 text-right text-xs font-bold whitespace-nowrap tabular-nums ${
                        Number(order.outstandingAmount ?? 0) > 0 ? 'text-danger' : 'text-ink-muted'
                      }`}
                    >
                      {formatCurrency(order.outstandingAmount)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      {/* Modals */}
      <CustomerFormModal
        open={editOpen}
        mode="edit"
        customer={customer}
        onClose={() => setEditOpen(false)}
        onSaved={(saved) => {
          setEditOpen(false);
          setCustomer(saved);
          showToast({
            title: 'Customer updated',
            description: `${saved.customerCode} · ${saved.customerName} saved.`,
            variant: 'success',
          });
          void loadDetails();
        }}
      />

      <DeactivateCustomerDialog
        customer={deactivateOpen ? customer : null}
        onClose={() => setDeactivateOpen(false)}
        onDeactivated={(updated) => {
          setDeactivateOpen(false);
          setCustomer(updated);
          showToast({
            title: 'Customer deactivated',
            description: `${updated.customerCode} is now inactive.`,
            variant: 'info',
          });
          void loadDetails();
        }}
      />
    </div>
  );
}
