import { useCallback, useEffect, useState } from 'react';
import axios from 'axios';
import {
  Cog,
  IndianRupee,
  LogOut,
  MapPin,
  Phone,
  RefreshCw,
  User,
  Wallet,
  Wheat,
} from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import {
  getFarmerPortalMillingBatches,
  getFarmerPortalOverview,
  getFarmerPortalPayments,
  getFarmerPortalProcurements,
  getFarmerPortalProfile,
  type FarmerMillingRecord,
  type FarmerPaymentSummaryItem,
  type FarmerPortalOverview,
  type FarmerProcurementRecord,
} from '../api/farmerPortalApi';
import { Alert } from '../components/ui/Alert';
import { Badge } from '../components/ui/Badge';
import { BrandLogo } from '../components/ui/BrandLogo';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatCurrency, formatDateOnly, formatWeight } from '../lib/format';
import { formatFarmerAddress, type Farmer } from '../types/farmer';

type TabKey = 'overview' | 'procurements' | 'milling' | 'payments' | 'profile';

function paymentBadgeVariant(status: string | null | undefined): 'success' | 'warning' | 'danger' {
  if (status === 'PAID') return 'success';
  if (status === 'PARTIALLY_PAID') return 'warning';
  return 'danger';
}

export default function FarmerDashboardPage() {
  const { logout } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [tab, setTab] = useState<TabKey>('overview');
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [profile, setProfile] = useState<Farmer | null>(null);
  const [overview, setOverview] = useState<FarmerPortalOverview | null>(null);
  const [procurements, setProcurements] = useState<FarmerProcurementRecord[]>([]);
  const [millingBatches, setMillingBatches] = useState<FarmerMillingRecord[]>([]);
  const [payments, setPayments] = useState<FarmerPaymentSummaryItem[]>([]);

  const loadAll = useCallback(async (signal?: AbortSignal, showSpinner = false) => {
    if (showSpinner) setRefreshing(true);
    else setLoading(true);
    setError(null);

    try {
      const [prof, ov, proc, mill, pay] = await Promise.all([
        getFarmerPortalProfile(signal),
        getFarmerPortalOverview(signal),
        getFarmerPortalProcurements(signal),
        getFarmerPortalMillingBatches(signal),
        getFarmerPortalPayments(signal),
      ]);
      if (signal?.aborted) return;
      setProfile(prof);
      setOverview(ov);
      setProcurements(proc);
      setMillingBatches(mill);
      setPayments(pay);
    } catch (err) {
      if (axios.isCancel(err) || signal?.aborted) return;
      setError(normalizeApiError(err).message);
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void loadAll(controller.signal);
    return () => controller.abort();
  }, [loadAll]);

  async function handleLogout() {
    await logout();
    showToast({ title: 'Signed out', description: 'You have exited the Farmer Portal.', variant: 'info' });
    navigate('/farmer/login', { replace: true });
  }

  const procSum = overview?.procurementSummary;
  const millSum = overview?.millingSummary;

  const tabs: { key: TabKey; label: string }[] = [
    { key: 'overview', label: 'Overview' },
    { key: 'procurements', label: `Procurements (${procurements.length})` },
    { key: 'milling', label: `Milling (${millingBatches.length})` },
    { key: 'payments', label: `Payments (${payments.length})` },
    { key: 'profile', label: 'Profile' },
  ];

  return (
    <div className="min-h-screen bg-canvas">
      {/* Clean Mobile-First Top Bar */}
      <header className="sticky top-0 z-20 border-b border-line bg-sidebar text-white">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between gap-3 px-4 sm:px-6">
          <div className="flex min-w-0 items-center gap-3">
            <BrandLogo className="h-8.5 w-8.5 shrink-0" variant="light" />
            <div className="min-w-0">
              <p className="truncate text-sm font-bold leading-tight text-white">
                {profile?.fullName || 'Farmer Portal'}
              </p>
              <p className="truncate font-mono text-[11px] text-grain-light">
                {profile?.farmerCode || 'RiceMill ERP'}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            <Button
              variant="ghost"
              size="sm"
              className="text-emerald-100 hover:bg-sidebar-hover hover:text-white"
              onClick={() => void loadAll(undefined, true)}
              isLoading={refreshing}
            >
              {!refreshing && <RefreshCw className="h-4 w-4" />}
              <span className="hidden sm:inline">Refresh</span>
            </Button>
            <Button
              variant="ghost"
              size="sm"
              className="text-emerald-100 hover:bg-sidebar-hover hover:text-white"
              onClick={() => void handleLogout()}
            >
              <LogOut className="h-4 w-4" />
              <span className="hidden sm:inline">Sign out</span>
            </Button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-6xl space-y-5 px-4 py-5 sm:px-6 sm:py-6">
        {/* Navigation Pills */}
        <nav
          aria-label="Farmer portal sections"
          className="flex gap-2 overflow-x-auto pb-1"
        >
          {tabs.map((item) => (
            <button
              key={item.key}
              type="button"
              onClick={() => setTab(item.key)}
              className={`shrink-0 cursor-pointer rounded-xl px-4 py-2 text-xs font-semibold transition-colors ${
                tab === item.key
                  ? 'bg-brand text-white shadow-xs'
                  : 'border border-line bg-white text-ink-secondary hover:text-ink'
              }`}
            >
              {item.label}
            </button>
          ))}
        </nav>

        {loading ? (
          <div className="space-y-4">
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              {Array.from({ length: 4 }).map((_, i) => (
                <Skeleton key={i} className="h-24 rounded-2xl" />
              ))}
            </div>
            <Skeleton className="h-64 rounded-2xl" />
          </div>
        ) : error ? (
          <Card>
            <ErrorState
              title="Unable to load your records"
              message={error}
              onRetry={() => void loadAll()}
            />
          </Card>
        ) : (
          <>
            {tab === 'overview' && (
              <div className="space-y-5">
                <section className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                  <Card className="p-5">
                    <p className="flex items-center gap-1.5 text-xs font-semibold text-ink-muted uppercase">
                      <Wheat className="h-4 w-4 text-grain" />
                      Paddy Supplied
                    </p>
                    <p className="tabular-nums mt-2 text-2xl font-bold text-ink">
                      {formatWeight(procSum?.totalNetWeight)}
                    </p>
                    <p className="mt-1 text-xs text-ink-secondary">
                      {procSum?.totalProcurementCount ?? 0} procurement entries
                    </p>
                  </Card>

                  <Card className="p-5">
                    <p className="flex items-center gap-1.5 text-xs font-semibold text-ink-muted uppercase">
                      <IndianRupee className="h-4 w-4 text-brand" />
                      Procurement Value
                    </p>
                    <p className="tabular-nums mt-2 text-2xl font-bold text-ink">
                      {formatCurrency(procSum?.totalProcurementAmount)}
                    </p>
                    <p className="mt-1 text-xs text-ink-secondary">Total recorded value</p>
                  </Card>

                  <Card className="p-5">
                    <p className="flex items-center gap-1.5 text-xs font-semibold text-ink-muted uppercase">
                      <Wallet className="h-4 w-4 text-success" />
                      Payments Received
                    </p>
                    <p className="tabular-nums mt-2 text-2xl font-bold text-success">
                      {formatCurrency(procSum?.totalPaidAmount)}
                    </p>
                    <p className="mt-1 text-xs text-ink-secondary">Against procurements</p>
                  </Card>

                  <Card className="p-5">
                    <p className="flex items-center gap-1.5 text-xs font-semibold text-ink-muted uppercase">
                      <IndianRupee className="h-4 w-4 text-warning" />
                      Outstanding Balance
                    </p>
                    <p className="tabular-nums mt-2 text-2xl font-bold text-warning">
                      {formatCurrency(procSum?.totalBalanceAmount)}
                    </p>
                    <p className="mt-1 text-xs text-ink-secondary">
                      {millSum?.totalBatchCount ?? 0} milling batches recorded
                    </p>
                  </Card>
                </section>

                {overview?.unsupportedMetrics && overview.unsupportedMetrics.length > 0 && (
                  <Alert variant="info" title="Available backend metrics note">
                    <ul className="list-disc space-y-1 pl-4">
                      {overview.unsupportedMetrics.map((note, idx) => (
                        <li key={idx}>{note}</li>
                      ))}
                    </ul>
                  </Alert>
                )}

                <Card>
                  <CardHeader
                    title="Milling Summary"
                    subtitle="Aggregated processing figures for your account"
                  />
                  <CardBody className="grid grid-cols-1 gap-4 sm:grid-cols-3">
                    <div>
                      <p className="text-xs text-ink-muted">Paddy Processed</p>
                      <p className="tabular-nums mt-1 text-lg font-bold text-ink">
                        {formatWeight(millSum?.totalInputPaddyWeight)}
                      </p>
                    </div>
                    <div>
                      <p className="text-xs text-ink-muted">Total Output</p>
                      <p className="tabular-nums mt-1 text-lg font-bold text-ink">
                        {formatWeight(millSum?.totalOutputWeight)}
                      </p>
                    </div>
                    <div>
                      <p className="text-xs text-ink-muted">Milling Charges Balance</p>
                      <p className="tabular-nums mt-1 text-lg font-bold text-ink">
                        {formatCurrency(millSum?.totalBalanceAmount)}
                      </p>
                    </div>
                  </CardBody>
                </Card>
              </div>
            )}

            {tab === 'procurements' && (
              <Card className="overflow-hidden">
                <CardHeader title="Procurement History" subtitle="All paddy deliveries recorded under your Farmer Code" />
                {procurements.length === 0 ? (
                  <EmptyState
                    icon={Wheat}
                    title="No procurement records yet"
                    description="Your paddy deliveries will appear here once recorded by the mill."
                  />
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full min-w-[720px] border-collapse text-left text-sm">
                      <thead>
                        <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                          <th className="px-5 py-3">Reference</th>
                          <th className="px-4 py-3">Date</th>
                          <th className="px-4 py-3">Variety</th>
                          <th className="px-4 py-3 text-right">Net Weight</th>
                          <th className="px-4 py-3 text-right">Rate/kg</th>
                          <th className="px-4 py-3 text-right">Total</th>
                          <th className="px-5 py-3">Status</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {procurements.map((p) => (
                          <tr key={p.id}>
                            <td className="px-5 py-3 font-mono text-xs font-semibold text-brand">
                              {p.procurementCode}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-xs text-ink-secondary">
                              {formatDateOnly(p.procurementDate)}
                            </td>
                            <td className="px-4 py-3 text-ink">{p.paddyVariety}</td>
                            <td className="tabular-nums px-4 py-3 text-right font-medium text-ink">
                              {formatWeight(p.netWeight)}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-right text-ink-secondary">
                              {formatCurrency(p.pricePerKg)}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-right font-semibold text-ink">
                              {formatCurrency(p.totalAmount)}
                            </td>
                            <td className="px-5 py-3">
                              <Badge variant={paymentBadgeVariant(p.paymentStatus)}>
                                {p.paymentStatus || 'UNPAID'}
                              </Badge>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </Card>
            )}

            {tab === 'milling' && (
              <Card className="overflow-hidden">
                <CardHeader title="Milling History" subtitle="Rice output and by-products from your batches" />
                {millingBatches.length === 0 ? (
                  <EmptyState
                    icon={Cog}
                    title="No milling records yet"
                    description="Your processed milling batches will appear here once recorded."
                  />
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full min-w-[780px] border-collapse text-left text-sm">
                      <thead>
                        <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                          <th className="px-5 py-3">Batch Code</th>
                          <th className="px-4 py-3">Date</th>
                          <th className="px-4 py-3 text-right">Paddy In</th>
                          <th className="px-4 py-3 text-right">Head / Broken Rice</th>
                          <th className="px-4 py-3 text-right">Bran / Husk</th>
                          <th className="px-5 py-3">Payment</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {millingBatches.map((b) => (
                          <tr key={b.id}>
                            <td className="px-5 py-3 font-mono text-xs font-semibold text-brand">
                              {b.batchCode}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-xs text-ink-secondary">
                              {formatDateOnly(b.millingDate)}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-right font-medium text-ink">
                              {formatWeight(b.inputPaddyWeight)}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-right text-xs text-ink-secondary">
                              {formatWeight(b.headRiceWeight)} / {formatWeight(b.brokenRiceWeight)}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-right text-xs text-ink-secondary">
                              {formatWeight(b.branWeight)} / {formatWeight(b.huskWeight)}
                            </td>
                            <td className="px-5 py-3">
                              <Badge variant={paymentBadgeVariant(b.paymentStatus)}>
                                {b.paymentStatus || 'UNPAID'}
                              </Badge>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </Card>
            )}

            {tab === 'payments' && (
              <Card className="overflow-hidden">
                <CardHeader
                  title="Payment Summaries"
                  subtitle="Per-record paid and pending balances (individual transaction method/reference ledger is not yet stored in backend)"
                />
                {payments.length === 0 ? (
                  <EmptyState
                    icon={Wallet}
                    title="No payment records yet"
                    description="Balances appear here once procurements or milling charges are recorded."
                  />
                ) : (
                  <div className="overflow-x-auto">
                    <table className="w-full min-w-[680px] border-collapse text-left text-sm">
                      <thead>
                        <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                          <th className="px-5 py-3">Reference</th>
                          <th className="px-4 py-3">Type</th>
                          <th className="px-4 py-3">Date</th>
                          <th className="px-4 py-3 text-right">Total</th>
                          <th className="px-4 py-3 text-right">Paid</th>
                          <th className="px-4 py-3 text-right">Pending</th>
                          <th className="px-5 py-3">Status</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-line">
                        {payments.map((item) => (
                          <tr key={`${item.sourceType}-${item.referenceCode}`}>
                            <td className="px-5 py-3 font-mono text-xs font-semibold text-brand">
                              {item.referenceCode}
                            </td>
                            <td className="px-4 py-3">
                              <Badge variant={item.sourceType === 'PROCUREMENT' ? 'grain' : 'info'}>
                                {item.sourceType}
                              </Badge>
                            </td>
                            <td className="tabular-nums px-4 py-3 text-xs text-ink-secondary">
                              {formatDateOnly(item.date)}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-right text-ink">
                              {formatCurrency(item.totalAmount)}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-right font-semibold text-success">
                              {formatCurrency(item.paidAmount)}
                            </td>
                            <td className="tabular-nums px-4 py-3 text-right font-semibold text-warning">
                              {formatCurrency(item.balanceAmount)}
                            </td>
                            <td className="px-5 py-3">
                              <Badge variant={paymentBadgeVariant(item.paymentStatus)}>
                                {item.paymentStatus}
                              </Badge>
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                )}
              </Card>
            )}

            {tab === 'profile' && profile && (
              <Card>
                <CardHeader title="My Farmer Profile" subtitle="Registered details linked to your OTP login" />
                <CardBody className="space-y-4">
                  <div className="flex items-center gap-3">
                    <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-brand text-white">
                      <User className="h-6 w-6" />
                    </div>
                    <div>
                      <p className="text-base font-bold text-ink">{profile.fullName}</p>
                      <p className="font-mono text-xs text-brand">{profile.farmerCode}</p>
                    </div>
                  </div>
                  <div className="grid grid-cols-1 gap-4 border-t border-line pt-4 text-sm sm:grid-cols-2">
                    <div>
                      <p className="text-xs text-ink-muted flex items-center gap-1">
                        <Phone className="h-3.5 w-3.5" /> Registered Mobile
                      </p>
                      <p className="tabular-nums mt-1 font-semibold text-ink">{profile.phoneNumber}</p>
                    </div>
                    <div>
                      <p className="text-xs text-ink-muted flex items-center gap-1">
                        <MapPin className="h-3.5 w-3.5" /> Address
                      </p>
                      <p className="mt-1 font-medium text-ink">
                        {formatFarmerAddress(profile) || 'Not provided'}
                      </p>
                    </div>
                    <div>
                      <p className="text-xs text-ink-muted">Village / Mandal</p>
                      <p className="mt-1 font-medium text-ink">
                        {profile.village || '—'} / {profile.mandal || '—'}
                      </p>
                    </div>
                    <div>
                      <p className="text-xs text-ink-muted">District / PIN</p>
                      <p className="mt-1 font-medium text-ink">
                        {profile.district || '—'} / {profile.pinCode || '—'}
                      </p>
                    </div>
                  </div>
                </CardBody>
              </Card>
            )}
          </>
        )}
      </main>
    </div>
  );
}
