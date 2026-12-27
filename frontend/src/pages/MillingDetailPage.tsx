import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import {
  ArrowLeft,
  Calendar,
  PackageCheck,
  Pencil,
  Phone,
  RefreshCw,
  Trash2,
  User,
  Wheat,
} from 'lucide-react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { getActiveFarmers } from '../api/farmerApi';
import {
  getFarmerMillingSummary,
  getMillingBatchById,
  getMillingOutputInventoryMap,
} from '../api/millingApi';
import { DeactivateMillingDialog } from '../components/milling/DeactivateMillingDialog';
import { MillingTypeBadge, OwnershipTypeBadge } from '../components/milling/MillingBadges';
import { MillingBatchFormModal } from '../components/milling/MillingBatchFormModal';
import { PostMillingOutputDialog } from '../components/milling/PostMillingOutputDialog';
import { PaymentStatusBadge } from '../components/procurements/PaymentStatusBadge';
import { Alert } from '../components/ui/Alert';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import {
  formatCount,
  formatCurrency,
  formatDateOnly,
  formatDateTime,
  formatPercent,
  formatWeight,
} from '../lib/format';
import type { Farmer } from '../types/farmer';
import {
  MILLING_OUTPUT_CATEGORIES,
  MILLING_OUTPUT_LABELS,
  isWeightUnit,
  type FarmerMillingSummary,
  type InventoryItemSnapshot,
  type MillingBatch,
  type MillingOutputCategory,
} from '../types/milling';

function DetailItem({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">{label}</dt>
      <dd className="mt-1 text-sm font-medium text-ink">{value}</dd>
    </div>
  );
}

export default function MillingDetailPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [batch, setBatch] = useState<MillingBatch | null>(null);
  const [farmerSummary, setFarmerSummary] = useState<FarmerMillingSummary | null>(null);
  const [inventoryMap, setInventoryMap] = useState<
    Partial<Record<MillingOutputCategory, InventoryItemSnapshot>>
  >({});
  const [activeFarmers, setActiveFarmers] = useState<Farmer[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [isNotFound, setIsNotFound] = useState(false);

  const [editOpen, setEditOpen] = useState(false);
  const [postOpen, setPostOpen] = useState(false);
  const [deactivateOpen, setDeactivateOpen] = useState(false);

  const loadDetails = useCallback(
    async (signal?: AbortSignal) => {
      if (!id || !/^\d+$/.test(id)) {
        setIsNotFound(true);
        setError('The requested milling batch ID is invalid.');
        setLoading(false);
        return;
      }

      setLoading(true);
      setError(null);
      setIsNotFound(false);

      try {
        const data = await getMillingBatchById(id, signal);
        if (signal?.aborted) return;
        setBatch(data);

        const [summary, invMap, farmers] = await Promise.all([
          getFarmerMillingSummary(data.farmerId, signal).catch(() => null),
          data.millingType === 'DIRECT_PROCUREMENT'
            ? getMillingOutputInventoryMap(signal).catch(() => ({}))
            : Promise.resolve({}),
          canWrite ? getActiveFarmers(signal).catch(() => []) : Promise.resolve([]),
        ]);
        if (!signal?.aborted) {
          setFarmerSummary(summary);
          setInventoryMap(invMap);
          setActiveFarmers(farmers);
        }
      } catch (err) {
        if (axios.isCancel(err) || signal?.aborted) return;
        const normalized = normalizeApiError(err);
        setIsNotFound(normalized.status === 404);
        setError(normalized.message);
      } finally {
        if (!signal?.aborted) setLoading(false);
      }
    },
    [id, canWrite],
  );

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

  if (error || !batch) {
    return (
      <div className="space-y-4">
        <Link to="/milling">
          <Button variant="outline" size="sm">
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Milling Batches
          </Button>
        </Link>
        <Card className="p-6">
          <ErrorState
            title={isNotFound ? 'Milling batch not found' : 'Unable to load milling batch'}
            message={error ?? 'The milling batch record could not be loaded.'}
            onRetry={isNotFound ? undefined : () => void loadDetails()}
          />
        </Card>
      </div>
    );
  }

  const input = Number(batch.inputPaddyWeight || 0);
  const head = Number(batch.headRiceWeight || 0);
  const broken = Number(batch.brokenRiceWeight || 0);
  const bran = Number(batch.branWeight || 0);
  const husk = Number(batch.huskWeight || 0);
  const loss = Number(batch.processingLossWeight || 0);
  const pct = (w: number) => (input > 0 ? (w / input) * 100 : 0);

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <Link
            to="/milling"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-ink-muted hover:text-brand"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Milling Batches
          </Link>
          <div className="mt-2 flex flex-wrap items-center gap-2.5">
            <h1 className="font-mono text-2xl font-bold tracking-tight text-ink">
              {batch.batchCode}
            </h1>
            <MillingTypeBadge type={batch.millingType} />
            <OwnershipTypeBadge ownership={batch.ownershipType} />
          </div>
          <p className="mt-1 text-sm text-ink-secondary">
            {batch.paddyVariety} milled on {formatDateOnly(batch.millingDate)} for {batch.farmerName}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" size="sm" onClick={() => void loadDetails()}>
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && batch.millingType === 'DIRECT_PROCUREMENT' && (
            <Button variant="primary" size="sm" onClick={() => setPostOpen(true)}>
              <PackageCheck className="h-4 w-4" />
              Post to Inventory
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

      {/* KPI Summary Cards */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card className="p-4">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Input Paddy Weight
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatWeight(batch.inputPaddyWeight)}
          </p>
          <p className="mt-0.5 text-xs text-ink-muted">{batch.paddyVariety}</p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Total Output Weight
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-success">
            {formatWeight(batch.totalOutputWeight)}
          </p>
          <p className="mt-0.5 text-xs text-ink-muted">
            Yield: {formatPercent(pct(Number(batch.totalOutputWeight || 0)))}
          </p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Processing Loss
          </p>
          <p className="mt-1 tabular-nums text-2xl font-bold text-ink">
            {formatWeight(batch.processingLossWeight)}
          </p>
          <p className="mt-0.5 text-xs text-ink-muted">{formatPercent(pct(loss))} of input</p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
            Milling Charge Balance
          </p>
          <p
            className={`mt-1 tabular-nums text-2xl font-bold ${
              batch.balanceAmount > 0 ? 'text-danger' : 'text-success'
            }`}
          >
            {formatCurrency(batch.balanceAmount)}
          </p>
          <div className="mt-1">
            <PaymentStatusBadge status={batch.paymentStatus} />
          </div>
        </Card>
      </div>

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          {/* Output & Yield Breakdown */}
          <Card>
            <CardHeader
              title="Output & Yield Breakdown"
              subtitle="Distribution of head rice, broken rice, bran, husk, and processing loss."
            />
            <CardBody className="space-y-5">
              <div className="flex h-3.5 w-full overflow-hidden rounded-full bg-canvas">
                {head > 0 && (
                  <div className="bg-emerald-600" style={{ width: `${pct(head)}%` }} title="Head Rice" />
                )}
                {broken > 0 && (
                  <div className="bg-emerald-300" style={{ width: `${pct(broken)}%` }} title="Broken Rice" />
                )}
                {bran > 0 && (
                  <div className="bg-amber-500" style={{ width: `${pct(bran)}%` }} title="Rice Bran" />
                )}
                {husk > 0 && (
                  <div className="bg-stone-400" style={{ width: `${pct(husk)}%` }} title="Rice Husk" />
                )}
                {loss > 0 && (
                  <div className="bg-red-400" style={{ width: `${pct(loss)}%` }} title="Processing Loss" />
                )}
              </div>

              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                {[
                  { label: 'Head Rice', color: 'bg-emerald-600', value: head },
                  { label: 'Broken Rice', color: 'bg-emerald-300', value: broken },
                  { label: 'Rice Bran', color: 'bg-amber-500', value: bran },
                  { label: 'Rice Husk', color: 'bg-stone-400', value: husk },
                  { label: 'Processing Loss', color: 'bg-red-400', value: loss },
                ].map((item) => (
                  <div key={item.label} className="rounded-xl border border-line bg-surface-subtle p-3">
                    <div className="flex items-center gap-2 text-xs text-ink-muted">
                      <span className={`h-2.5 w-2.5 rounded-full ${item.color}`} />
                      <span>{item.label}</span>
                    </div>
                    <p className="mt-1 tabular-nums text-base font-bold text-ink">
                      {formatWeight(item.value)}
                    </p>
                    <p className="tabular-nums text-[11px] text-ink-muted">
                      {formatPercent(pct(item.value))}
                    </p>
                  </div>
                ))}
              </div>
            </CardBody>
          </Card>

          {/* Charges & Audit Notes */}
          <Card>
            <CardHeader title="Milling Charges & Notes" />
            <CardBody className="space-y-4">
              <dl className="grid gap-4 sm:grid-cols-4">
                <DetailItem
                  label="Charge / kg"
                  value={formatCurrency(batch.millingChargePerKg)}
                />
                <DetailItem
                  label="Total Charge"
                  value={formatCurrency(batch.totalMillingCharge)}
                />
                <DetailItem label="Paid Amount" value={formatCurrency(batch.paidAmount)} />
                <DetailItem label="Balance Due" value={formatCurrency(batch.balanceAmount)} />
              </dl>

              <div className="grid gap-4 border-t border-line pt-4 sm:grid-cols-2">
                <div className="flex items-start gap-2.5">
                  <Calendar className="mt-0.5 h-4 w-4 text-ink-muted" />
                  <DetailItem label="Created At" value={formatDateTime(batch.createdAt)} />
                </div>
                <div className="flex items-start gap-2.5">
                  <Wheat className="mt-0.5 h-4 w-4 text-ink-muted" />
                  <DetailItem label="Last Updated" value={formatDateTime(batch.updatedAt)} />
                </div>
              </div>

              <div className="border-t border-line pt-4">
                <DetailItem label="Notes" value={batch.notes || 'No notes recorded.'} />
              </div>
            </CardBody>
          </Card>

          {/* Inventory Posting Readiness / Ownership Guard */}
          {batch.millingType === 'CUSTOM_MILLING' ? (
            <Alert variant="warning" title="Farmer-owned output (do not post to mill stock)">
              This batch is <strong>CUSTOM_MILLING</strong> ({batch.ownershipType}). Output rice and
              by-products belong to the farmer and are intentionally hidden from the inventory
              posting action here so farmer-owned stock is never mixed into mill-owned inventory.
            </Alert>
          ) : (
            <Card>
              <CardHeader
                title="Output Inventory Mapping (Read-Only)"
                subtitle="Active inventory items that receive this batch's outputs when posted."
                action={
                  canWrite ? (
                    <Button variant="outline" size="sm" onClick={() => setPostOpen(true)}>
                      <PackageCheck className="h-3.5 w-3.5" />
                      Post Output
                    </Button>
                  ) : undefined
                }
              />
              <CardBody className="divide-y divide-line p-0">
                {MILLING_OUTPUT_CATEGORIES.map((category) => {
                  const target = inventoryMap[category];
                  return (
                    <div
                      key={category}
                      className="flex flex-wrap items-center justify-between gap-3 px-5 py-3 text-xs sm:px-6"
                    >
                      <div>
                        <p className="font-semibold text-ink">{MILLING_OUTPUT_LABELS[category]}</p>
                        <p className="text-[11px] text-ink-muted">
                          {target
                            ? `${target.itemName} (${target.itemCode}, ${target.unitOfMeasurement})`
                            : 'No active inventory item configured'}
                        </p>
                      </div>
                      <div className="text-right">
                        {target ? (
                          <>
                            <p className="tabular-nums font-semibold text-ink">
                              {formatWeight(target.currentStock, target.unitOfMeasurement)}
                            </p>
                            {!isWeightUnit(target.unitOfMeasurement) && (
                              <p className="text-[11px] font-medium text-danger">
                                Incompatible unit
                              </p>
                            )}
                          </>
                        ) : (
                          <span className="text-[11px] font-medium text-warning">Missing item</span>
                        )}
                      </div>
                    </div>
                  );
                })}
              </CardBody>
            </Card>
          )}

          <Alert variant="info" title="Accounting limitation">
            Milling charges are stored on <code className="font-mono text-[11px]">milling_batches</code>{' '}
            only—the backend does not automatically post General Ledger journal entries for milling
            fees.
          </Alert>
        </div>

        {/* Right Sidebar: Farmer, Source Procurement, Farmer Milling Summary */}
        <div className="space-y-6">
          <Card>
            <CardHeader title="Farmer & Source" />
            <CardBody className="space-y-3">
              <div className="flex items-center gap-3">
                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-brand-soft text-brand">
                  <User className="h-5 w-5" />
                </div>
                <div className="min-w-0">
                  <p className="truncate text-sm font-bold text-ink">{batch.farmerName}</p>
                  <p className="text-xs text-ink-muted">Farmer ID #{batch.farmerId}</p>
                </div>
              </div>
              {batch.farmerPhoneNumber && (
                <div className="flex items-center gap-2 text-sm text-ink-secondary">
                  <Phone className="h-4 w-4 text-ink-muted" />
                  <span className="tabular-nums">{batch.farmerPhoneNumber}</span>
                </div>
              )}
              <Link to={`/farmers/${batch.farmerId}`} className="block pt-1">
                <Button variant="outline" size="sm" className="w-full">
                  View Farmer Profile
                </Button>
              </Link>

              {batch.procurementId && batch.procurementCode && (
                <div className="border-t border-line pt-3">
                  <p className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                    Source Procurement
                  </p>
                  <Link
                    to={`/procurements/${batch.procurementId}`}
                    className="mt-1 inline-block font-mono text-sm font-semibold text-brand hover:underline"
                  >
                    {batch.procurementCode}
                  </Link>
                </div>
              )}
            </CardBody>
          </Card>

          {farmerSummary && (
            <Card>
              <CardHeader
                title="Farmer Milling Summary"
                subtitle="Cumulative active totals across all batches"
              />
              <CardBody className="space-y-3 text-sm">
                <div className="flex items-center justify-between">
                  <span className="text-ink-secondary">Total Batches</span>
                  <span className="tabular-nums font-semibold text-ink">
                    {formatCount(farmerSummary.totalBatchCount)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-ink-secondary">Total Input Paddy</span>
                  <span className="tabular-nums font-semibold text-ink">
                    {formatWeight(farmerSummary.totalInputPaddyWeight)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-ink-secondary">Total Output</span>
                  <span className="tabular-nums font-semibold text-success">
                    {formatWeight(farmerSummary.totalOutputWeight)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-ink-secondary">Total Charges</span>
                  <span className="tabular-nums font-semibold text-ink">
                    {formatCurrency(farmerSummary.totalMillingCharge)}
                  </span>
                </div>
                <div className="flex items-center justify-between">
                  <span className="text-ink-secondary">Total Paid</span>
                  <span className="tabular-nums font-semibold text-success">
                    {formatCurrency(farmerSummary.totalPaidAmount)}
                  </span>
                </div>
                <div className="flex items-center justify-between border-t border-line pt-3">
                  <span className="font-medium text-ink">Balance Due</span>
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

      {/* Dialogs */}
      <MillingBatchFormModal
        open={editOpen}
        mode="edit"
        activeFarmers={activeFarmers}
        initialBatch={batch}
        onClose={() => setEditOpen(false)}
        onSaved={(updated) => {
          setEditOpen(false);
          setBatch(updated);
          showToast({
            title: 'Milling batch updated',
            description: `${updated.batchCode} recalculated by server.`,
            variant: 'success',
          });
          void loadDetails();
        }}
      />

      <PostMillingOutputDialog
        batch={postOpen ? batch : null}
        onClose={() => setPostOpen(false)}
        onPosted={(res) => {
          showToast({
            title: res.alreadyPosted ? 'Already posted' : 'Output posted to inventory',
            description: res.alreadyPosted
              ? `${res.batchCode} already has MILLING inventory entries.`
              : `${res.batchCode}: posted ${res.itemsPosted} output item(s).`,
            variant: res.alreadyPosted ? 'info' : 'success',
          });
          // Refresh inventory availability silently so the dialog stays open showing posted transactions
          void getMillingOutputInventoryMap()
            .then(setInventoryMap)
            .catch(() => undefined);
        }}
      />

      <DeactivateMillingDialog
        batch={deactivateOpen ? batch : null}
        onClose={() => setDeactivateOpen(false)}
        onDeactivated={(updated) => {
          setDeactivateOpen(false);
          showToast({
            title: 'Milling batch deactivated',
            description: `${updated.batchCode} removed from active list.`,
            variant: 'info',
          });
          navigate('/milling', { replace: true });
        }}
      />
    </div>
  );
}
