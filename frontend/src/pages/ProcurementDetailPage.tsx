import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import {
  ArrowLeft,
  Banknote,
  Calendar,
  Pencil,
  Phone,
  RefreshCw,
  Scale,
  Trash2,
  Truck,
  User,
  Wheat,
} from 'lucide-react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { getActiveFarmers } from '../api/farmerApi';
import { getFarmerProcurementSummary, getProcurementById } from '../api/procurementApi';
import { DeactivateProcurementDialog } from '../components/procurements/DeactivateProcurementDialog';
import { PaymentStatusBadge } from '../components/procurements/PaymentStatusBadge';
import { ProcurementFormModal } from '../components/procurements/ProcurementFormModal';
import { RecordPaymentModal } from '../components/procurements/RecordPaymentModal';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatCount, formatCurrency, formatDateOnly, formatDateTime, formatWeight } from '../lib/format';
import type { Farmer } from '../types/farmer';
import type { FarmerProcurementSummary, Procurement } from '../types/procurement';

function DetailItem({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">{label}</dt>
      <dd className="mt-1 text-sm font-medium text-ink">{value}</dd>
    </div>
  );
}

export default function ProcurementDetailPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [procurement, setProcurement] = useState<Procurement | null>(null);
  const [farmerSummary, setFarmerSummary] = useState<FarmerProcurementSummary | null>(null);
  const [activeFarmers, setActiveFarmers] = useState<Farmer[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [isNotFound, setIsNotFound] = useState(false);

  const [editOpen, setEditOpen] = useState(false);
  const [paymentOpen, setPaymentOpen] = useState(false);
  const [deactivateOpen, setDeactivateOpen] = useState(false);

  const loadDetails = useCallback(
    async (signal?: AbortSignal) => {
      if (!id || !/^\d+$/.test(id)) {
        setIsNotFound(true);
        setError('The requested procurement ID is invalid.');
        setLoading(false);
        return;
      }

      setLoading(true);
      setError(null);
      setIsNotFound(false);

      try {
        const data = await getProcurementById(id, signal);
        if (signal?.aborted) return;
        setProcurement(data);

        const [summary, farmers] = await Promise.all([
          getFarmerProcurementSummary(data.farmerId, signal).catch(() => null),
          canWrite ? getActiveFarmers(signal).catch(() => []) : Promise.resolve([]),
        ]);
        if (!signal?.aborted) {
          setFarmerSummary(summary);
          setActiveFarmers(farmers);
        }
      } catch (err) {
        if (axios.isCancel(err) || signal?.aborted) return;
        const normalized = normalizeApiError(err);
        setIsNotFound(normalized.status === 404);
        setError(normalized.message);
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
        }
      }
    },
    [id, canWrite],
  );

  useEffect(() => {
    const controller = new AbortController();
    void loadDetails(controller.signal);
    return () => controller.abort();
  }, [loadDetails]);

  function refreshAfterMutation(updated: Procurement, title: string, description: string) {
    setProcurement(updated);
    showToast({ title, description, variant: 'success' });
    void getFarmerProcurementSummary(updated.farmerId)
      .then(setFarmerSummary)
      .catch(() => undefined);
  }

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

  if (error || !procurement) {
    return (
      <div className="space-y-4">
        <Link to="/procurements">
          <Button variant="outline" size="sm">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Procurements
          </Button>
        </Link>
        <Card className="p-6">
          <ErrorState
            title={isNotFound ? 'Procurement not found' : 'Unable to load procurement'}
            message={error ?? 'The procurement record could not be loaded.'}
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
            to="/procurements"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-ink-muted hover:text-brand"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Procurements
          </Link>
          <div className="mt-2 flex flex-wrap items-center gap-2.5">
            <h1 className="font-mono text-2xl font-bold tracking-tight text-ink">
              {procurement.procurementCode}
            </h1>
            <PaymentStatusBadge status={procurement.paymentStatus} />
          </div>
          <p className="mt-1 text-sm text-ink-secondary">
            {procurement.paddyVariety} procured from {procurement.farmerName} on{' '}
            {formatDateOnly(procurement.procurementDate)}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => void loadDetails()}>
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && procurement.balanceAmount > 0 && (
            <Button variant="primary" size="sm" onClick={() => setPaymentOpen(true)}>
              <Banknote className="h-4 w-4" />
              Update Payment
            </Button>
          )}
          {canWrite && (
            <>
              <Button variant="outline" size="sm" onClick={() => setEditOpen(true)}>
                <Pencil className="h-3.5 w-3.5" />
                Edit
              </Button>
              <Button variant="danger" size="sm" onClick={() => setDeactivateOpen(true)}>
                <Trash2 className="h-3.5 w-3.5" />
                Deactivate
              </Button>
            </>
          )}
        </div>
      </div>

      {/* Pricing & Payment Summary Cards */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card className="p-4">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Net Paddy Weight
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatWeight(procurement.netWeight)}
          </p>
          <p className="mt-0.5 text-xs text-ink-muted">
            @ {formatCurrency(procurement.pricePerKg)} / kg
          </p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Total Amount
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatCurrency(procurement.totalAmount)}
          </p>
          <p className="mt-0.5 text-xs text-ink-muted">Server-computed total</p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Paid Amount
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-success">
            {formatCurrency(procurement.paidAmount)}
          </p>
          <p className="mt-0.5 text-xs text-ink-muted">Recorded against lot</p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Outstanding Balance
          </p>
          <p
            className={`mt-1 tabular-nums text-2xl font-bold ${
              procurement.balanceAmount > 0 ? 'text-danger' : 'text-success'
            }`}
          >
            {formatCurrency(procurement.balanceAmount)}
          </p>
          <p className="mt-0.5 text-xs text-ink-muted">
            {procurement.balanceAmount > 0 ? 'Due to farmer' : 'Settled in full'}
          </p>
        </Card>
      </div>

      <div className="grid gap-6 lg:grid-cols-3">
        {/* Weight & Record Details */}
        <div className="space-y-6 lg:col-span-2">
          <Card>
            <CardHeader
              title="Quantity & Weight Breakdown"
              subtitle="Recorded in kilograms (kg). Net weight equals gross weight minus tare weight."
            />
            <CardBody>
              <dl className="grid gap-5 sm:grid-cols-3">
                <DetailItem label="Gross Weight" value={formatWeight(procurement.grossWeight)} />
                <DetailItem label="Tare Weight" value={formatWeight(procurement.tareWeight)} />
                <DetailItem label="Net Weight" value={formatWeight(procurement.netWeight)} />
                <DetailItem label="Price per kg" value={formatCurrency(procurement.pricePerKg)} />
                <DetailItem label="Paddy Variety" value={procurement.paddyVariety} />
                <DetailItem
                  label="Procurement Date"
                  value={formatDateOnly(procurement.procurementDate)}
                />
              </dl>
            </CardBody>
          </Card>

          <Card>
            <CardHeader title="Logistics, Notes & Audit Timestamps" />
            <CardBody className="space-y-4">
              <div className="grid gap-4 sm:grid-cols-2">
                <div className="flex items-start gap-2.5">
                  <Truck className="mt-0.5 h-4 w-4 text-ink-muted" />
                  <DetailItem
                    label="Vehicle Number"
                    value={procurement.vehicleNumber || 'Not recorded'}
                  />
                </div>
                <div className="flex items-start gap-2.5">
                  <Calendar className="mt-0.5 h-4 w-4 text-ink-muted" />
                  <DetailItem label="Created At" value={formatDateTime(procurement.createdAt)} />
                </div>
                <div className="flex items-start gap-2.5">
                  <Scale className="mt-0.5 h-4 w-4 text-ink-muted" />
                  <DetailItem label="Last Updated" value={formatDateTime(procurement.updatedAt)} />
                </div>
                <div className="flex items-start gap-2.5">
                  <Wheat className="mt-0.5 h-4 w-4 text-ink-muted" />
                  <DetailItem label="Record ID" value={`#${procurement.id}`} />
                </div>
              </div>
              <div className="border-t border-line pt-4">
                <DetailItem label="Notes" value={procurement.notes || 'No notes recorded.'} />
              </div>
            </CardBody>
          </Card>

          <Alert variant="info" title="Payment history limitation">
            The backend stores cumulative <code className="font-mono text-[11px]">paidAmount</code>{' '}
            and <code className="font-mono text-[11px]">balanceAmount</code> directly on the{' '}
            <code className="font-mono text-[11px]">procurements</code> table (no separate
            procurement payment ledger endpoint). Updating a payment replaces the accounting journal
            entry via <code className="font-mono text-[11px]">PUT /api/v1/procurements/{procurement.id}</code>.
          </Alert>
        </div>

        {/* Farmer Snapshot & Summary */}
        <div className="space-y-6">
          <Card>
            <CardHeader title="Farmer Information" />
            <CardBody className="space-y-3">
              <div className="flex items-center gap-3">
                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-brand-soft text-brand">
                  <User className="h-5 w-5" />
                </div>
                <div className="min-w-0">
                  <p className="truncate text-sm font-bold text-ink">{procurement.farmerName}</p>
                  <p className="text-xs text-ink-muted">Farmer ID #{procurement.farmerId}</p>
                </div>
              </div>
              {procurement.farmerPhoneNumber && (
                <div className="flex items-center gap-2 text-sm text-ink-secondary">
                  <Phone className="h-4 w-4 text-ink-muted" />
                  <span className="tabular-nums">{procurement.farmerPhoneNumber}</span>
                </div>
              )}
              <Link to={`/farmers/${procurement.farmerId}`} className="block pt-1">
                <Button variant="outline" size="sm" className="w-full">
                  View Farmer Profile
                </Button>
              </Link>
            </CardBody>
          </Card>

          {farmerSummary && (
            <Card>
              <CardHeader
                title="Farmer Procurement Summary"
                subtitle="Cumulative active totals across all lots"
              />
              <CardBody className="space-y-3 text-sm">
                <div className="flex items-center justify-between">
                  <span className="text-ink-secondary">Total Lots</span>
                  <span className="tabular-nums font-semibold text-ink">
                    {formatCount(farmerSummary.totalProcurementCount)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-ink-secondary">Total Net Weight</span>
                  <span className="tabular-nums font-semibold text-ink">
                    {formatWeight(farmerSummary.totalNetWeight)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-ink-secondary">Total Value</span>
                  <span className="tabular-nums font-semibold text-ink">
                    {formatCurrency(farmerSummary.totalProcurementAmount)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-ink-secondary">Total Paid</span>
                  <span className="tabular-nums font-semibold text-success">
                    {formatCurrency(farmerSummary.totalPaidAmount)}
                  </span>
                </div>
                <div className="flex items-center justify-between border-t border-line pt-3">
                  <span className="font-medium text-ink">Total Outstanding</span>
                  <span
                    className={`tabular-nums font-bold ${
                      farmerSummary.totalBalanceAmount > 0 ? 'text-danger' : 'text-success'
                    }`}
                  >
                    {formatCurrency(farmerSummary.totalBalanceAmount)}
                  </span>
                </div>
              </CardBody>
            </Card>
          )}
        </div>
      </div>

      {/* Modals */}
      <ProcurementFormModal
        open={editOpen}
        mode="edit"
        activeFarmers={activeFarmers}
        initialProcurement={procurement}
        onClose={() => setEditOpen(false)}
        onSaved={(updated) => {
          setEditOpen(false);
          refreshAfterMutation(
            updated,
            'Procurement updated',
            `${updated.procurementCode} totals and journal entry have been updated.`,
          );
        }}
      />

      <RecordPaymentModal
        open={paymentOpen}
        procurement={procurement}
        onClose={() => setPaymentOpen(false)}
        onSaved={(updated) => {
          setPaymentOpen(false);
          refreshAfterMutation(
            updated,
            'Payment updated',
            `${updated.procurementCode} paid total is now ${formatCurrency(updated.paidAmount)}.`,
          );
        }}
      />

      <DeactivateProcurementDialog
        procurement={deactivateOpen ? procurement : null}
        onClose={() => setDeactivateOpen(false)}
        onDeactivated={(updated) => {
          setDeactivateOpen(false);
          showToast({
            title: 'Procurement deactivated',
            description: `${updated.procurementCode} has been deactivated and its journal entry reversed.`,
            variant: 'info',
          });
          navigate('/procurements', { replace: true });
        }}
      />
    </div>
  );
}
