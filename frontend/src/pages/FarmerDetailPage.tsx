import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import {
  ArrowLeft,
  Calendar,
  MapPin,
  Pencil,
  Phone,
  RefreshCw,
  UserCheck,
  UserMinus,
  Wheat,
} from 'lucide-react';
import { Link, useParams } from 'react-router-dom';
import { getFarmerById } from '../api/farmerApi';
import { DeactivateFarmerDialog } from '../components/farmers/DeactivateFarmerDialog';
import { FarmerFormModal } from '../components/farmers/FarmerFormModal';
import { ReactivateFarmerDialog } from '../components/farmers/ReactivateFarmerDialog';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatDateTime } from '../lib/format';
import { formatFarmerAddress, type Farmer } from '../types/farmer';

function DetailItem({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-[11px] font-semibold tracking-wider text-ink-muted uppercase">{label}</dt>
      <dd className="mt-1 text-sm font-medium text-ink">{value}</dd>
    </div>
  );
}

export default function FarmerDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [farmer, setFarmer] = useState<Farmer | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [isNotFound, setIsNotFound] = useState(false);

  const [editOpen, setEditOpen] = useState(false);
  const [deactivateOpen, setDeactivateOpen] = useState(false);
  const [reactivateOpen, setReactivateOpen] = useState(false);

  const loadFarmer = useCallback(async (signal?: AbortSignal) => {
    if (!id || !/^\d+$/.test(id)) {
      setIsNotFound(true);
      setError('The requested farmer ID is invalid.');
      setLoading(false);
      return;
    }

    setLoading(true);
    setError(null);
    setIsNotFound(false);

    try {
      const data = await getFarmerById(id, signal);
      if (!signal?.aborted) {
        setFarmer(data);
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
  }, [id]);

  useEffect(() => {
    const controller = new AbortController();
    void loadFarmer(controller.signal);
    return () => controller.abort();
  }, [loadFarmer]);

  function handleUpdated(updated: Farmer) {
    setEditOpen(false);
    setFarmer(updated);
    showToast({
      title: 'Farmer updated',
      description: `${updated.fullName} (${updated.farmerCode}) profile has been refreshed.`,
      variant: 'success',
    });
  }

  function handleDeactivated(updated: Farmer) {
    setDeactivateOpen(false);
    setFarmer(updated);
  }

  function handleReactivated(updated: Farmer) {
    setReactivateOpen(false);
    setFarmer(updated);
  }

  if (loading) {
    return (
      <div className="space-y-6">
        <Skeleton className="h-10 w-64" />
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
          <Skeleton className="h-64 rounded-2xl lg:col-span-5" />
          <Skeleton className="h-64 rounded-2xl lg:col-span-7" />
        </div>
      </div>
    );
  }

  if (error || !farmer) {
    return (
      <div className="space-y-5">
        <Link
          to="/farmers"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-brand hover:underline"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          Back to Farmers Directory
        </Link>
        <Card>
          <ErrorState
            title={isNotFound ? 'Farmer not found' : 'Could not load farmer details'}
            message={error || 'The requested farmer record could not be retrieved.'}
            onRetry={isNotFound ? undefined : () => void loadFarmer()}
          />
          {isNotFound && (
            <div className="flex justify-center pb-8">
              <Link to="/farmers">
                <Button variant="primary" size="sm">
                  <ArrowLeft className="h-4 w-4" />
                  Return to Farmers List
                </Button>
              </Link>
            </div>
          )}
        </Card>
      </div>
    );
  }

  const fullAddress = formatFarmerAddress(farmer);

  return (
    <div className="animate-fade-in space-y-6">
      {/* Top breadcrumb-style back link + actions */}
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <Link
            to="/farmers"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-brand hover:underline"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to Farmers Directory
          </Link>

          <div className="mt-2 flex flex-wrap items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight text-ink sm:text-[26px]">
              {farmer.fullName}
            </h1>
            <Badge variant={farmer.active ? 'success' : 'neutral'}>
              {farmer.active ? 'Active' : 'Inactive'}
            </Badge>
          </div>
          <p className="mt-1 font-mono text-xs font-medium text-ink-muted">
            Farmer Code: {farmer.farmerCode}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <Button variant="outline" size="sm" onClick={() => void loadFarmer()}>
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && (
            <>
              <Button variant="secondary" size="sm" onClick={() => setEditOpen(true)}>
                <Pencil className="h-3.5 w-3.5" />
                Edit Farmer
              </Button>
              {farmer.active ? (
                <Button
                  variant="outline"
                  size="sm"
                  className="border-red-200 text-danger hover:bg-danger-soft"
                  onClick={() => setDeactivateOpen(true)}
                >
                  <UserMinus className="h-3.5 w-3.5" />
                  Deactivate
                </Button>
              ) : (
                <Button
                  variant="primary"
                  size="sm"
                  onClick={() => setReactivateOpen(true)}
                >
                  <UserCheck className="h-3.5 w-3.5" />
                  Reactivate Farmer
                </Button>
              )}
            </>
          )}
        </div>
      </div>

      {/* Details Grid */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Personal & Contact Card */}
        <Card className="lg:col-span-5">
          <CardHeader title="Profile & Contact" subtitle="Primary identity and phone numbers" />
          <CardBody className="space-y-5">
            <div className="flex items-center gap-4">
              <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-brand text-lg font-bold text-white shadow-xs">
                {farmer.fullName
                  .split(/\s+/)
                  .slice(0, 2)
                  .map((p) => p[0])
                  .join('')
                  .toUpperCase()}
              </div>
              <div className="min-w-0">
                <p className="truncate text-base font-bold text-ink">{farmer.fullName}</p>
                <p className="font-mono text-xs text-brand">{farmer.farmerCode}</p>
              </div>
            </div>

            <div className="space-y-3 border-t border-line pt-4">
              <div className="flex items-center justify-between gap-3 rounded-xl border border-line bg-surface-subtle px-4 py-3">
                <div className="flex items-center gap-2.5 text-xs font-semibold text-ink-secondary">
                  <Phone className="h-4 w-4 text-brand" />
                  Primary Phone
                </div>
                <a
                  href={`tel:${farmer.phoneNumber}`}
                  className="tabular-nums text-sm font-semibold text-ink hover:text-brand"
                >
                  {farmer.phoneNumber}
                </a>
              </div>

              <div className="flex items-center justify-between gap-3 rounded-xl border border-line bg-surface-subtle px-4 py-3">
                <div className="flex items-center gap-2.5 text-xs font-semibold text-ink-secondary">
                  <Phone className="h-4 w-4 text-ink-muted" />
                  Alternate Phone
                </div>
                {farmer.alternatePhoneNumber ? (
                  <a
                    href={`tel:${farmer.alternatePhoneNumber}`}
                    className="tabular-nums text-sm font-semibold text-ink hover:text-brand"
                  >
                    {farmer.alternatePhoneNumber}
                  </a>
                ) : (
                  <span className="text-xs text-ink-muted">Not provided</span>
                )}
              </div>
            </div>

            <div className="grid grid-cols-1 gap-3 border-t border-line pt-4 text-xs">
              <div className="flex items-center justify-between gap-2">
                <span className="inline-flex items-center gap-1.5 text-ink-muted">
                  <Calendar className="h-3.5 w-3.5" />
                  Registered On
                </span>
                <span className="tabular-nums font-medium text-ink">
                  {formatDateTime(farmer.createdAt)}
                </span>
              </div>
              <div className="flex items-center justify-between gap-2">
                <span className="inline-flex items-center gap-1.5 text-ink-muted">
                  <Calendar className="h-3.5 w-3.5" />
                  Last Updated
                </span>
                <span className="tabular-nums font-medium text-ink">
                  {formatDateTime(farmer.updatedAt)}
                </span>
              </div>
            </div>
          </CardBody>
        </Card>

        {/* Address & History Context */}
        <div className="space-y-6 lg:col-span-7">
          <Card>
            <CardHeader
              title="Complete Address"
              subtitle="Location details recorded for this farmer"
              action={<MapPin className="h-4 w-4 text-brand" />}
            />
            <CardBody className="space-y-5">
              {fullAddress ? (
                <div className="rounded-xl border border-[#cde0d8] bg-brand-soft/50 px-4 py-3 text-sm font-medium text-brand-dark">
                  {fullAddress}
                </div>
              ) : (
                <p className="rounded-xl border border-line bg-surface-subtle px-4 py-3 text-xs text-ink-muted">
                  No address details have been added yet. Use “Edit Farmer” to record village,
                  mandal, district, state, and PIN code.
                </p>
              )}

              <dl className="grid grid-cols-1 gap-5 sm:grid-cols-2 lg:grid-cols-3">
                <DetailItem label="Village" value={farmer.village || '—'} />
                <DetailItem label="Mandal" value={farmer.mandal || '—'} />
                <DetailItem label="District" value={farmer.district || '—'} />
                <DetailItem label="State" value={farmer.state || '—'} />
                <DetailItem label="PIN Code" value={farmer.pinCode || '—'} />
                <DetailItem
                  label="Record Status"
                  value={farmer.active ? 'Active' : 'Inactive (Soft Deleted)'}
                />
              </dl>
            </CardBody>
          </Card>

          <Card>
            <CardHeader
              title="Linked Mill History"
              subtitle="Procurements and milling records remain linked even after deactivation"
              action={<Wheat className="h-4 w-4 text-grain" />}
            />
            <CardBody>
              <p className="text-xs leading-relaxed text-ink-secondary">
                Detailed procurement history and milling batch summaries for{' '}
                <strong className="text-ink">{farmer.farmerCode}</strong> will appear here when
                the Procurements and Milling modules are connected in the next phase. Deactivating
                a farmer never removes historical transactions.
              </p>
            </CardBody>
          </Card>
        </div>
      </div>

      {/* Edit & Deactivate Modals */}
      <FarmerFormModal
        open={editOpen}
        mode="edit"
        initialFarmer={farmer}
        onClose={() => setEditOpen(false)}
        onSaved={(updated) => handleUpdated(updated)}
      />

      <DeactivateFarmerDialog
        farmer={deactivateOpen ? farmer : null}
        onClose={() => setDeactivateOpen(false)}
        onDeactivated={handleDeactivated}
      />

      <ReactivateFarmerDialog
        farmer={reactivateOpen ? farmer : null}
        onClose={() => setReactivateOpen(false)}
        onReactivated={handleReactivated}
      />
    </div>
  );
}
