import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import {
  ArrowLeft,
  ArrowUpRight,
  Ban,
  BookOpen,
  CheckCircle2,
  PackageCheck,
  Pencil,
  RefreshCw,
  Wallet,
} from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { getSalesOrderById, getSalesOrderSummary } from '../api/salesApi';
import { EditSalesOrderModal } from '../components/sales/EditSalesOrderModal';
import { RecordSalesPaymentModal } from '../components/sales/RecordSalesPaymentModal';
import {
  SalesOrderStatusBadge,
  SalesPaymentStatusBadge,
  StockDeductedBadge,
} from '../components/sales/SalesBadges';
import {
  SalesLifecycleDialog,
  type SalesLifecycleAction,
} from '../components/sales/SalesLifecycleDialog';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatCurrency, formatDateOnly, formatDateTime, formatWeight } from '../lib/format';
import {
  SALES_ORDER_STATUS_LABELS,
  canCancelSalesOrder,
  canCompleteSalesOrder,
  canConfirmSalesOrder,
  canEditSalesOrder,
  canRecordPayment,
  getItemDiscountsSum,
  getOrderLevelDiscount,
  type SalesOrder,
  type SalesOrderSummary,
} from '../types/sales';

function DetailField({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">{label}</dt>
      <dd className="mt-1 text-sm font-medium text-ink">{value}</dd>
    </div>
  );
}

export default function SalesDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [order, setOrder] = useState<SalesOrder | null>(null);
  const [summary, setSummary] = useState<SalesOrderSummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [isNotFound, setIsNotFound] = useState(false);

  const [editOpen, setEditOpen] = useState(false);
  const [paymentOpen, setPaymentOpen] = useState(false);
  const [lifecycleAction, setLifecycleAction] = useState<SalesLifecycleAction | null>(null);

  const loadDetails = useCallback(async (signal?: AbortSignal) => {
    if (!id || !/^\d+$/.test(id)) {
      setIsNotFound(true);
      setError('The requested sales order ID is invalid.');
      setLoading(false);
      return;
    }

    setLoading(true);
    setError(null);
    setIsNotFound(false);

    try {
      const [orderData, summaryData] = await Promise.all([
        getSalesOrderById(id, signal),
        getSalesOrderSummary(id, signal).catch(() => null),
      ]);
      if (signal?.aborted) return;
      setOrder(orderData);
      setSummary(summaryData);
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

  if (error || !order) {
    return (
      <div className="space-y-4">
        <Link to="/sales">
          <Button variant="outline" size="sm">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Sales Orders
          </Button>
        </Link>
        <Card className="p-6">
          <ErrorState
            title={isNotFound ? 'Sales order not found' : 'Unable to load sales order'}
            message={error ?? 'The sales order record could not be loaded.'}
            onRetry={isNotFound ? undefined : () => void loadDetails()}
          />
        </Card>
      </div>
    );
  }

  const itemDiscounts = getItemDiscountsSum(order);
  const orderDiscount = getOrderLevelDiscount(order);
  const creditExceedWarning =
    canConfirmSalesOrder(order) &&
    summary?.availableCredit !== null &&
    summary?.availableCredit !== undefined &&
    Number(order.outstandingAmount ?? 0) > Number(summary.availableCredit);

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <Link
            to="/sales"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-ink-muted hover:text-brand"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Sales Orders
          </Link>
          <div className="mt-2 flex flex-wrap items-center gap-2.5">
            <h1 className="font-mono text-2xl font-bold tracking-tight text-ink">
              {order.orderNumber}
            </h1>
            <SalesOrderStatusBadge status={order.orderStatus} />
            <SalesPaymentStatusBadge status={order.paymentStatus} />
            <StockDeductedBadge deducted={Boolean(order.stockDeducted)} />
          </div>
          <p className="mt-1 text-sm text-ink-secondary">
            Customer:{' '}
            <Link
              to={`/customers/${order.customerId}`}
              className="font-semibold text-brand hover:underline"
            >
              {order.customerName}
            </Link>{' '}
            · Ordered {formatDateOnly(order.orderDate)}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => void loadDetails()}>
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && canEditSalesOrder(order) && (
            <Button variant="outline" size="sm" onClick={() => setEditOpen(true)}>
              <Pencil className="h-3.5 w-3.5" />
              Edit Draft
            </Button>
          )}
          {canWrite && canConfirmSalesOrder(order) && (
            <Button variant="primary" size="sm" onClick={() => setLifecycleAction('confirm')}>
              <PackageCheck className="h-3.5 w-3.5" />
              Confirm Order
            </Button>
          )}
          {canWrite && canCompleteSalesOrder(order) && (
            <Button variant="primary" size="sm" onClick={() => setLifecycleAction('complete')}>
              <CheckCircle2 className="h-3.5 w-3.5" />
              Complete Order
            </Button>
          )}
          {canWrite && canRecordPayment(order) && (
            <Button variant="secondary" size="sm" onClick={() => setPaymentOpen(true)}>
              <Wallet className="h-3.5 w-3.5" />
              Record Payment
            </Button>
          )}
          {canWrite && canCancelSalesOrder(order) && (
            <Button variant="danger" size="sm" onClick={() => setLifecycleAction('cancel')}>
              <Ban className="h-3.5 w-3.5" />
              Cancel
            </Button>
          )}
        </div>
      </div>

      {creditExceedWarning && (
        <Alert variant="warning" title="Credit limit warning">
          This draft’s unpaid total ({formatCurrency(order.outstandingAmount)}) exceeds the
          customer’s available credit ({formatCurrency(summary?.availableCredit)}). Confirmation may
          be rejected by the backend unless credit limit is higher or a prepayment is recorded first.
        </Alert>
      )}

      {/* KPI Summary */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Order Total
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatCurrency(order.totalAmount)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">
            {order.items?.length ?? 0} line {(order.items?.length ?? 0) === 1 ? 'item' : 'items'}
          </p>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Paid Amount
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-success">
            {formatCurrency(order.paidAmount)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">
            {order.orderStatus === 'DRAFT' ? 'Draft prepayment (advance)' : 'Applied to order'}
          </p>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Outstanding Balance
          </p>
          <p
            className={`mt-1 tabular-nums text-2xl font-bold ${
              Number(order.outstandingAmount ?? 0) > 0 ? 'text-danger' : 'text-success'
            }`}
          >
            {formatCurrency(order.outstandingAmount)}
          </p>
          <p className="mt-1 text-xs text-ink-muted">Payment status: {order.paymentStatus}</p>
        </Card>

        <Card className="p-4 sm:p-5">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Customer Available Credit
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {summary?.availableCredit !== null && summary?.availableCredit !== undefined
              ? formatCurrency(summary.availableCredit)
              : '—'}
          </p>
          <p className="mt-1 text-xs text-ink-muted">From order summary endpoint</p>
        </Card>
      </div>

      {/* Order Info + References */}
      <div className="grid gap-6 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <CardHeader title="Order Information" />
          <CardBody>
            <dl className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
              <DetailField label="Order Number" value={order.orderNumber} />
              <DetailField label="Order Date" value={formatDateOnly(order.orderDate)} />
              <DetailField
                label="Delivery Date"
                value={order.deliveryDate ? formatDateOnly(order.deliveryDate) : 'Not set'}
              />
              <DetailField label="Customer" value={order.customerName} />
              <DetailField label="Customer Type" value={order.customerType} />
              <DetailField
                label="Inventory Status"
                value={order.stockDeducted ? 'Stock Deducted (SALE)' : 'Not Deducted'}
              />
              <DetailField label="Created At" value={formatDateTime(order.createdAt)} />
              <DetailField label="Last Updated" value={formatDateTime(order.updatedAt)} />
              <DetailField label="Notes" value={order.notes?.trim() || '—'} />
            </dl>
          </CardBody>
        </Card>

        <Card>
          <CardHeader title="Linked References" subtitle="Inventory & Accounting" />
          <CardBody className="space-y-3 text-xs leading-relaxed text-ink-secondary">
            <div>
              <p className="font-semibold text-ink">Customer Profile</p>
              <Link
                to={`/customers/${order.customerId}`}
                className="mt-0.5 inline-flex items-center gap-1 font-medium text-brand hover:underline"
              >
                {order.customerName}
                <ArrowUpRight className="h-3 w-3" />
              </Link>
            </div>

            <div className="border-t border-line pt-3">
              <p className="flex items-center gap-1.5 font-semibold text-ink">
                <BookOpen className="h-3.5 w-3.5 text-brand" />
                Accounting Journal Entries
              </p>
              {order.orderStatus === 'DRAFT' ? (
                <p className="mt-1 text-ink-muted">
                  Confirmation posts <code className="font-mono">JE-SO-{order.orderNumber}</code>.
                  Prepayments post <code className="font-mono">JE-PAY-{order.orderNumber}-*</code>.
                </p>
              ) : (
                <p className="mt-1 text-ink-muted">
                  Posted under journal number{' '}
                  <code className="font-mono text-ink">JE-SO-{order.orderNumber}</code>
                  {order.orderStatus === 'CANCELLED' ? ' (reversed on cancellation)' : ''}. Payments
                  use prefix <code className="font-mono">JE-PAY-{order.orderNumber}-*</code>.
                </p>
              )}
            </div>

            <div className="border-t border-line pt-3 text-ink-muted">
              Individual payment-row history is not yet exposed by a GET endpoint; cumulative paid
              and outstanding amounts are shown above.
            </div>
          </CardBody>
        </Card>
      </div>

      {/* Line Items Table */}
      <Card>
        <CardHeader
          title="Order Line Items"
          subtitle="Products, quantities, pricing, discounts, taxes, and line totals."
        />
        <div className="overflow-x-auto">
          <table className="w-full min-w-[780px] border-collapse text-left text-sm">
            <thead>
              <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                <th className="px-5 py-3">Product</th>
                <th className="px-4 py-3 text-right">Quantity</th>
                <th className="px-4 py-3 text-right">Unit Price</th>
                <th className="px-4 py-3 text-right">Discount</th>
                <th className="px-4 py-3 text-right">Tax</th>
                <th className="px-5 py-3 text-right">Line Total</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {(order.items ?? []).map((item) => (
                <tr key={item.id} className="hover:bg-surface-subtle/70">
                  <td className="px-5 py-3.5">
                    <Link
                      to={`/inventory/${item.inventoryItemId}`}
                      className="inline-flex items-center gap-1 font-semibold text-ink hover:text-brand"
                    >
                      {item.inventoryItemName}
                      <ArrowUpRight className="h-3 w-3 opacity-60" />
                    </Link>
                    <div className="font-mono text-[11px] text-ink-muted">{item.itemCode}</div>
                  </td>
                  <td className="px-4 py-3.5 text-right tabular-nums text-ink">
                    {formatWeight(item.quantity, '')}
                  </td>
                  <td className="px-4 py-3.5 text-right tabular-nums text-ink-secondary">
                    {formatCurrency(item.unitPrice)}
                  </td>
                  <td className="px-4 py-3.5 text-right tabular-nums text-danger">
                    -{formatCurrency(item.discountAmount)}
                  </td>
                  <td className="px-4 py-3.5 text-right tabular-nums text-ink-secondary">
                    {formatCurrency(item.taxAmount)}
                  </td>
                  <td className="px-5 py-3.5 text-right font-bold tabular-nums text-ink">
                    {formatCurrency(item.lineTotal)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>

        {/* Totals Footer */}
        <div className="flex justify-end border-t border-line bg-surface-subtle/50 px-5 py-4 sm:px-6">
          <div className="w-full max-w-xs space-y-1.5 text-xs">
            <div className="flex justify-between">
              <span className="text-ink-muted">Subtotal</span>
              <span className="tabular-nums font-medium text-ink">
                {formatCurrency(order.subtotal)}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-ink-muted">Item Discounts</span>
              <span className="tabular-nums font-medium text-danger">
                -{formatCurrency(itemDiscounts)}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-ink-muted">Order-Level Discount</span>
              <span className="tabular-nums font-medium text-danger">
                -{formatCurrency(orderDiscount)}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-ink-muted">Total Tax</span>
              <span className="tabular-nums font-medium text-ink">
                {formatCurrency(order.taxAmount)}
              </span>
            </div>
            <div className="flex justify-between border-t border-line pt-2 text-sm font-bold text-ink">
              <span>Order Total</span>
              <span className="tabular-nums">{formatCurrency(order.totalAmount)}</span>
            </div>
            <div className="flex justify-between text-xs">
              <span className="text-ink-muted">Paid</span>
              <span className="tabular-nums font-semibold text-success">
                {formatCurrency(order.paidAmount)}
              </span>
            </div>
            <div className="flex justify-between text-xs">
              <span className="text-ink-muted">Outstanding</span>
              <span
                className={`tabular-nums font-bold ${
                  Number(order.outstandingAmount ?? 0) > 0 ? 'text-danger' : 'text-success'
                }`}
              >
                {formatCurrency(order.outstandingAmount)}
              </span>
            </div>
          </div>
        </div>
      </Card>

      {/* Modals */}
      <EditSalesOrderModal
        open={editOpen}
        order={order}
        onClose={() => setEditOpen(false)}
        onUpdated={(updated) => {
          setEditOpen(false);
          setOrder(updated);
          showToast({
            title: 'Draft order updated',
            description: `${updated.orderNumber} saved.`,
            variant: 'success',
          });
          void loadDetails();
        }}
      />

      <RecordSalesPaymentModal
        open={paymentOpen}
        order={order}
        onClose={() => setPaymentOpen(false)}
        onRecorded={(updated, paid) => {
          setPaymentOpen(false);
          setOrder(updated);
          showToast({
            title: 'Payment recorded',
            description: `${formatCurrency(paid)} recorded on ${updated.orderNumber}.`,
            variant: 'success',
          });
          void loadDetails();
        }}
      />

      <SalesLifecycleDialog
        order={lifecycleAction ? order : null}
        action={lifecycleAction}
        onClose={() => setLifecycleAction(null)}
        onCompleted={(updated, action) => {
          setLifecycleAction(null);
          setOrder(updated);
          showToast({
            title: `Order ${SALES_ORDER_STATUS_LABELS[updated.orderStatus]}`,
            description: `${updated.orderNumber} updated via ${action}.`,
            variant: action === 'cancel' ? 'info' : 'success',
          });
          void loadDetails();
        }}
      />
    </div>
  );
}
