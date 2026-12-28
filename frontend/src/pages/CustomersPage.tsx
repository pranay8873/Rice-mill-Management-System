import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import axios from 'axios';
import {
  ArrowDownUp,
  ChevronLeft,
  ChevronRight,
  CreditCard,
  Eye,
  IndianRupee,
  MapPin,
  Pencil,
  Phone,
  Plus,
  RefreshCw,
  Search,
  UserCheck,
  UserMinus,
  Users,
  X,
} from 'lucide-react';
import { Link } from 'react-router-dom';
import {
  getActiveCustomers,
  getCustomerByCode,
  getCustomersByCity,
  getCustomersByType,
  searchCustomerByPhone,
  searchCustomersByName,
} from '../api/customerApi';
import {
  CustomerStatusBadge,
  CustomerTypeBadge,
} from '../components/customers/CustomerBadges';
import { CustomerFormModal } from '../components/customers/CustomerFormModal';
import { DeactivateCustomerDialog } from '../components/customers/DeactivateCustomerDialog';
import { Alert } from '../components/ui/Alert';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Skeleton } from '../components/ui/Feedback';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { normalizeApiError } from '../lib/errors';
import { formatCount, formatCurrency, formatDateOnly } from '../lib/format';
import {
  CUSTOMER_TYPES,
  CUSTOMER_TYPE_LABELS,
  type Customer,
  type CustomerType,
} from '../types/customer';

type TypeFilter = 'ALL' | CustomerType;
type StatusFilter = 'ALL' | 'ACTIVE' | 'INACTIVE';
type SearchMode = 'local' | 'name' | 'phone' | 'code';
type SortKey = 'newest' | 'name_asc' | 'code_asc' | 'outstanding_desc' | 'credit_desc';

const PAGE_SIZES = [10, 25, 50] as const;

const selectClasses =
  'h-9.5 rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink transition-colors hover:border-[#b7bfb5] focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15';

export default function CustomersPage() {
  const { hasAnyRole } = useAuth();
  const { showToast } = useToast();
  // Backend CustomerController allows ADMIN, MANAGER, OPERATOR to create/update/deactivate
  const canWrite = hasAnyRole(['ADMIN', 'MANAGER', 'OPERATOR']);

  const [customers, setCustomers] = useState<Customer[]>([]);
  const [activeDirectory, setActiveDirectory] = useState<Customer[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [lookupError, setLookupError] = useState<string | null>(null);
  const [usingInactiveCapableEndpoint, setUsingInactiveCapableEndpoint] = useState(false);

  // Filters
  const [searchMode, setSearchMode] = useState<SearchMode>('local');
  const [searchInput, setSearchInput] = useState('');
  const debouncedSearch = useDebouncedValue(searchInput, 250);
  const [typeFilter, setTypeFilter] = useState<TypeFilter>('ALL');
  const [cityFilter, setCityFilter] = useState<string>('ALL');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [sortBy, setSortBy] = useState<SortKey>('newest');
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState<number>(10);

  // Modals
  const [formModal, setFormModal] = useState<{
    open: boolean;
    mode: 'create' | 'edit';
    customer: Customer | null;
  }>({ open: false, mode: 'create', customer: null });
  const [deactivateTarget, setDeactivateTarget] = useState<Customer | null>(null);

  const abortRef = useRef<AbortController | null>(null);

  // Always keep active directory snapshot fresh for KPI cards, city dropdown & recently added
  const loadActiveDirectory = useCallback(async (signal?: AbortSignal) => {
    const active = await getActiveCustomers(signal);
    if (!signal?.aborted) {
      setActiveDirectory(active);
    }
    return active;
  }, []);

  const fetchCustomers = useCallback(
    async (options?: { showSpinner?: boolean }) => {
      abortRef.current?.abort();
      const controller = new AbortController();
      abortRef.current = controller;

      if (options?.showSpinner) setRefreshing(true);
      else setLoading(true);
      setError(null);
      setLookupError(null);

      try {
        const trimmed = debouncedSearch.trim();

        // Exact server lookup modes (these backend endpoints also find inactive customers)
        if (trimmed && searchMode === 'phone') {
          setUsingInactiveCapableEndpoint(true);
          try {
            const found = await searchCustomerByPhone(trimmed, controller.signal);
            if (!controller.signal.aborted) {
              setCustomers([found]);
              setPage(1);
            }
          } catch (err) {
            if (axios.isCancel(err) || controller.signal.aborted) return;
            const norm = normalizeApiError(err);
            if (norm.status === 404) {
              setCustomers([]);
              setLookupError(`No customer found with phone number "${trimmed}".`);
            } else {
              throw err;
            }
          }
          void loadActiveDirectory(controller.signal).catch(() => null);
          return;
        }

        if (trimmed && searchMode === 'code') {
          setUsingInactiveCapableEndpoint(true);
          try {
            const found = await getCustomerByCode(trimmed.toUpperCase(), controller.signal);
            if (!controller.signal.aborted) {
              setCustomers([found]);
              setPage(1);
            }
          } catch (err) {
            if (axios.isCancel(err) || controller.signal.aborted) return;
            const norm = normalizeApiError(err);
            if (norm.status === 404) {
              setCustomers([]);
              setLookupError(`No customer found with code "${trimmed.toUpperCase()}".`);
            } else {
              throw err;
            }
          }
          void loadActiveDirectory(controller.signal).catch(() => null);
          return;
        }

        if (trimmed && searchMode === 'name') {
          setUsingInactiveCapableEndpoint(true);
          const rows = await searchCustomersByName(trimmed, controller.signal);
          if (!controller.signal.aborted) {
            setCustomers(rows);
            setPage(1);
          }
          void loadActiveDirectory(controller.signal).catch(() => null);
          return;
        }

        if (typeFilter !== 'ALL') {
          // GET /api/v1/customers/type/{type} returns active + inactive for that type
          setUsingInactiveCapableEndpoint(true);
          const rows = await getCustomersByType(typeFilter, controller.signal);
          if (!controller.signal.aborted) {
            setCustomers(rows);
            setPage(1);
          }
          void loadActiveDirectory(controller.signal).catch(() => null);
          return;
        }

        if (cityFilter !== 'ALL') {
          // GET /api/v1/customers/city/{city} returns active + inactive for that city
          setUsingInactiveCapableEndpoint(true);
          const rows = await getCustomersByCity(cityFilter, controller.signal);
          if (!controller.signal.aborted) {
            setCustomers(rows);
            setPage(1);
          }
          void loadActiveDirectory(controller.signal).catch(() => null);
          return;
        }

        setUsingInactiveCapableEndpoint(false);
        const rows = await loadActiveDirectory(controller.signal);
        if (!controller.signal.aborted) {
          setCustomers(rows);
          setPage(1);
        }
      } catch (err) {
        if (axios.isCancel(err) || controller.signal.aborted) return;
        setError(normalizeApiError(err).message);
      } finally {
        if (!controller.signal.aborted) {
          setLoading(false);
          setRefreshing(false);
        }
      }
    },
    [debouncedSearch, searchMode, typeFilter, cityFilter, loadActiveDirectory],
  );

  useEffect(() => {
    void fetchCustomers();
    return () => abortRef.current?.abort();
  }, [fetchCustomers]);

  // Distinct cities from active directory for filter dropdown
  const cityOptions = useMemo(() => {
    const set = new Set<string>();
    for (const c of activeDirectory) {
      if (c.city?.trim()) set.add(c.city.trim());
    }
    return Array.from(set).sort((a, b) => a.localeCompare(b));
  }, [activeDirectory]);

  // KPI metrics derived from activeDirectory (GET /api/v1/customers)
  const kpis = useMemo(() => {
    let totalCreditLimit = 0;
    let totalOutstanding = 0;
    let customersWithDues = 0;
    const typeCounts: Record<CustomerType, number> = {
      WHOLESALE: 0,
      RETAIL: 0,
      DISTRIBUTOR: 0,
      OTHER: 0,
    };

    for (const c of activeDirectory) {
      const credit = Number(c.creditLimit ?? 0);
      const due = Number(c.outstandingBalance ?? 0);
      totalCreditLimit += credit;
      totalOutstanding += due;
      if (due > 0) customersWithDues += 1;
      if (c.customerType in typeCounts) {
        typeCounts[c.customerType] += 1;
      }
    }

    return {
      activeCount: activeDirectory.length,
      totalCreditLimit,
      totalOutstanding,
      customersWithDues,
      typeCounts,
    };
  }, [activeDirectory]);

  const recentlyAdded = useMemo(() => {
    return [...activeDirectory]
      .sort((a, b) => (b.createdAt ?? '').localeCompare(a.createdAt ?? '') || b.id - a.id)
      .slice(0, 5);
  }, [activeDirectory]);

  const inactiveInCurrentView = useMemo(
    () => customers.filter((c) => !c.active).length,
    [customers],
  );

  // Filtered + sorted rows
  const filteredCustomers = useMemo(() => {
    const q = searchMode === 'local' ? debouncedSearch.trim().toLowerCase() : '';
    const rows = customers.filter((c) => {
      if (typeFilter !== 'ALL' && c.customerType !== typeFilter) return false;
      if (cityFilter !== 'ALL' && (c.city ?? '').trim().toLowerCase() !== cityFilter.toLowerCase()) {
        return false;
      }
      if (statusFilter === 'ACTIVE' && !c.active) return false;
      if (statusFilter === 'INACTIVE' && c.active) return false;
      if (q) {
        const hay = [
          c.customerName,
          c.customerCode,
          c.phoneNumber,
          c.alternatePhoneNumber,
          c.email,
          c.city,
          c.gstNumber,
        ]
          .filter(Boolean)
          .join(' ')
          .toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    return [...rows].sort((a, b) => {
      switch (sortBy) {
        case 'name_asc':
          return a.customerName.localeCompare(b.customerName);
        case 'code_asc':
          return a.customerCode.localeCompare(b.customerCode);
        case 'outstanding_desc':
          return Number(b.outstandingBalance ?? 0) - Number(a.outstandingBalance ?? 0);
        case 'credit_desc':
          return Number(b.creditLimit ?? 0) - Number(a.creditLimit ?? 0);
        case 'newest':
        default:
          return (b.createdAt ?? '').localeCompare(a.createdAt ?? '') || b.id - a.id;
      }
    });
  }, [customers, searchMode, debouncedSearch, typeFilter, cityFilter, statusFilter, sortBy]);

  const totalPages = Math.max(1, Math.ceil(filteredCustomers.length / pageSize));
  const safePage = Math.min(page, totalPages);
  const paginatedCustomers = useMemo(() => {
    const start = (safePage - 1) * pageSize;
    return filteredCustomers.slice(start, start + pageSize);
  }, [filteredCustomers, safePage, pageSize]);

  const hasActiveFilters = Boolean(
    searchInput.trim() || typeFilter !== 'ALL' || cityFilter !== 'ALL' || statusFilter !== 'ALL',
  );

  function clearFilters() {
    setSearchInput('');
    setSearchMode('local');
    setTypeFilter('ALL');
    setCityFilter('ALL');
    setStatusFilter('ALL');
    setLookupError(null);
    setPage(1);
  }

  function handleSaved(saved: Customer, mode: 'create' | 'edit') {
    setFormModal({ open: false, mode: 'create', customer: null });
    showToast({
      title: mode === 'create' ? 'Customer registered' : 'Customer updated',
      description: `${saved.customerCode} · ${saved.customerName}`,
      variant: 'success',
    });
    void fetchCustomers({ showSpinner: true });
  }

  function handleDeactivated(updated: Customer) {
    setDeactivateTarget(null);
    showToast({
      title: 'Customer deactivated',
      description: `${updated.customerCode} · ${updated.customerName} is now inactive.`,
      variant: 'info',
    });
    void fetchCustomers({ showSpinner: true });
  }

  return (
    <div className="animate-fade-in space-y-6">
      {/* Header */}
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">
            Mill Operations
          </p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink">Customers</h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Manage wholesale, retail, and distributor accounts, credit limits, and sales readiness.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <Button
            variant="outline"
            size="sm"
            onClick={() => void fetchCustomers({ showSpinner: true })}
            isLoading={refreshing}
          >
            <RefreshCw className="h-3.5 w-3.5" />
            Refresh
          </Button>
          {canWrite && (
            <Button
              variant="primary"
              size="sm"
              onClick={() => setFormModal({ open: true, mode: 'create', customer: null })}
            >
              <Plus className="h-4 w-4" />
              New Customer
            </Button>
          )}
        </div>
      </div>

      {/* Role notice for Accountant (read-only) */}
      {!canWrite && (
        <Alert variant="info" title="Read-only customer access">
          Creating, editing, and deactivating customers require <strong>ADMIN</strong>,{' '}
          <strong>MANAGER</strong>, or <strong>OPERATOR</strong> permissions.
        </Alert>
      )}

      {/* KPI Dashboard */}
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Active Customers
              </p>
              {loading && activeDirectory.length === 0 ? (
                <Skeleton className="mt-2 h-7 w-16" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCount(kpis.activeCount)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                {usingInactiveCapableEndpoint && inactiveInCurrentView > 0
                  ? `${inactiveInCurrentView} inactive in filtered view`
                  : 'Default API lists active only'}
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-brand-soft text-brand">
              <UserCheck className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Total Credit Limit
              </p>
              {loading && activeDirectory.length === 0 ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCurrency(kpis.totalCreditLimit)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Across active customers</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-info-soft text-info">
              <CreditCard className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Outstanding Balance
              </p>
              {loading && activeDirectory.length === 0 ? (
                <Skeleton className="mt-2 h-7 w-28" />
              ) : (
                <p
                  className={`mt-1.5 tabular-nums text-2xl font-bold ${
                    kpis.totalOutstanding > 0 ? 'text-danger' : 'text-success'
                  }`}
                >
                  {formatCurrency(kpis.totalOutstanding)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">
                {kpis.customersWithDues}{' '}
                {kpis.customersWithDues === 1 ? 'customer' : 'customers'} with balance due
              </p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-amber-200 bg-warning-soft text-warning">
              <IndianRupee className="h-5 w-5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-start justify-between gap-3">
            <div>
              <p className="text-xs font-semibold tracking-wide text-ink-muted uppercase">
                Cities Covered
              </p>
              {loading && activeDirectory.length === 0 ? (
                <Skeleton className="mt-2 h-7 w-16" />
              ) : (
                <p className="mt-1.5 tabular-nums text-2xl font-bold text-ink">
                  {formatCount(cityOptions.length)}
                </p>
              )}
              <p className="mt-1 text-xs text-ink-muted">Unique cities among active</p>
            </div>
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-line bg-grain-soft text-[#8a5b14]">
              <MapPin className="h-5 w-5" />
            </div>
          </div>
        </Card>
      </div>

      {/* Type Distribution + Recently Added */}
      {!error && (
        <div className="grid gap-5 lg:grid-cols-3">
          <Card className="lg:col-span-2">
            <CardHeader
              title="Customer Breakdown by Type"
              subtitle="Click any segment to query that type (includes inactive records from backend)."
            />
            <CardBody>
              {loading && activeDirectory.length === 0 ? (
                <Skeleton className="h-24 w-full" />
              ) : (
                <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                  {CUSTOMER_TYPES.map((type) => {
                    const count = kpis.typeCounts[type];
                    const share = kpis.activeCount > 0 ? (count / kpis.activeCount) * 100 : 0;
                    const active = typeFilter === type;
                    return (
                      <button
                        key={type}
                        type="button"
                        onClick={() => {
                          setTypeFilter((prev) => (prev === type ? 'ALL' : type));
                          setPage(1);
                        }}
                        className={[
                          'cursor-pointer rounded-xl border p-3.5 text-left transition-all',
                          active
                            ? 'border-brand bg-brand-soft/60 ring-1 ring-brand/20'
                            : 'border-line bg-surface-subtle hover:border-line-strong hover:bg-white',
                        ].join(' ')}
                      >
                        <CustomerTypeBadge type={type} />
                        <p className="mt-2.5 tabular-nums text-2xl font-bold text-ink">
                          {formatCount(count)}
                        </p>
                        <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-canvas">
                          <div
                            className="h-full rounded-full bg-brand transition-all"
                            style={{ width: `${Math.max(share, count > 0 ? 5 : 0)}%` }}
                          />
                        </div>
                        <p className="mt-1 text-[11px] tabular-nums text-ink-muted">
                          {share.toFixed(0)}% of active
                        </p>
                      </button>
                    );
                  })}
                </div>
              )}
            </CardBody>
          </Card>

          <Card>
            <CardHeader title="Recently Added" subtitle="Latest active registrations" />
            <CardBody className="p-0">
              {loading && recentlyAdded.length === 0 ? (
                <div className="space-y-3 p-5">
                  {Array.from({ length: 4 }).map((_, i) => (
                    <Skeleton key={i} className="h-10 w-full" />
                  ))}
                </div>
              ) : recentlyAdded.length === 0 ? (
                <div className="px-5 py-8 text-center text-xs text-ink-muted">
                  No customers registered yet.
                </div>
              ) : (
                <div className="divide-y divide-line">
                  {recentlyAdded.map((c) => (
                    <Link
                      key={c.id}
                      to={`/customers/${c.id}`}
                      className="flex items-center justify-between gap-3 px-5 py-3 transition-colors hover:bg-surface-subtle"
                    >
                      <div className="min-w-0">
                        <p className="truncate text-xs font-semibold text-ink">{c.customerName}</p>
                        <p className="mt-0.5 text-[11px] text-ink-muted">
                          <span className="font-mono">{c.customerCode}</span>
                          {c.city ? ` · ${c.city}` : ''}
                        </p>
                      </div>
                      <div className="shrink-0 text-right">
                        <Badge variant="neutral">{CUSTOMER_TYPE_LABELS[c.customerType]}</Badge>
                        <p className="mt-0.5 text-[10px] text-ink-muted">
                          {formatDateOnly(c.createdAt)}
                        </p>
                      </div>
                    </Link>
                  ))}
                </div>
              )}
            </CardBody>
          </Card>
        </div>
      )}

      {/* Main Directory Table */}
      {error ? (
        <Card className="p-6">
          <ErrorState
            title="Could not load customers"
            message={error}
            onRetry={() => void fetchCustomers()}
          />
        </Card>
      ) : (
        <Card>
          {/* Filter Toolbar */}
          <div className="space-y-2.5 border-b border-line bg-surface-subtle/60 px-5 py-3.5 sm:px-6">
            <div className="flex flex-wrap items-center gap-2.5">
              <select
                aria-label="Search mode"
                value={searchMode}
                onChange={(e) => {
                  setSearchMode(e.target.value as SearchMode);
                  setLookupError(null);
                  setPage(1);
                }}
                className={selectClasses}
              >
                <option value="local">Quick Filter (Active)</option>
                <option value="name">Server: By Name (All)</option>
                <option value="phone">Server: Exact Phone (All)</option>
                <option value="code">Server: Exact Code (All)</option>
              </select>

              <div className="relative min-w-[220px] flex-1">
                <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
                <input
                  type="text"
                  placeholder={
                    searchMode === 'phone'
                      ? 'Exact phone number…'
                      : searchMode === 'code'
                        ? 'Exact code e.g. CUST000001…'
                        : searchMode === 'name'
                          ? 'Search customer name on server…'
                          : 'Search name, code, phone, city, GST…'
                  }
                  value={searchInput}
                  onChange={(e) => {
                    setSearchInput(e.target.value);
                    setLookupError(null);
                    setPage(1);
                  }}
                  className="h-9.5 w-full rounded-lg border border-line-strong bg-white pr-8 pl-9 text-xs text-ink placeholder:text-ink-muted/75 focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
                />
                {searchInput && (
                  <button
                    type="button"
                    onClick={() => {
                      setSearchInput('');
                      setLookupError(null);
                      setPage(1);
                    }}
                    className="absolute top-1/2 right-2.5 -translate-y-1/2 cursor-pointer text-ink-muted hover:text-ink"
                    aria-label="Clear search"
                  >
                    <X className="h-3.5 w-3.5" />
                  </button>
                )}
              </div>

              <select
                aria-label="Filter by customer type"
                value={typeFilter}
                onChange={(e) => {
                  setTypeFilter(e.target.value as TypeFilter);
                  setPage(1);
                }}
                className={selectClasses}
              >
                <option value="ALL">All Types</option>
                {CUSTOMER_TYPES.map((type) => (
                  <option key={type} value={type}>
                    {CUSTOMER_TYPE_LABELS[type]}
                  </option>
                ))}
              </select>

              <select
                aria-label="Filter by city"
                value={cityFilter}
                onChange={(e) => {
                  setCityFilter(e.target.value);
                  setPage(1);
                }}
                className={selectClasses}
              >
                <option value="ALL">All Cities</option>
                {cityOptions.map((city) => (
                  <option key={city} value={city}>
                    {city}
                  </option>
                ))}
              </select>

              <select
                aria-label="Filter by status"
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value as StatusFilter);
                  setPage(1);
                }}
                className={selectClasses}
              >
                <option value="ALL">All Statuses</option>
                <option value="ACTIVE">Active</option>
                <option value="INACTIVE">Inactive</option>
              </select>

              <div className="inline-flex items-center gap-1.5">
                <ArrowDownUp className="h-3.5 w-3.5 text-ink-muted" />
                <select
                  aria-label="Sort customers"
                  value={sortBy}
                  onChange={(e) => setSortBy(e.target.value as SortKey)}
                  className={selectClasses}
                >
                  <option value="newest">Newest First</option>
                  <option value="name_asc">Name (A–Z)</option>
                  <option value="code_asc">Customer Code</option>
                  <option value="outstanding_desc">Highest Due</option>
                  <option value="credit_desc">Highest Credit Limit</option>
                </select>
              </div>

              {hasActiveFilters && (
                <Button variant="ghost" size="sm" onClick={clearFilters}>
                  Clear
                </Button>
              )}
            </div>

            <p className="text-[11px] text-ink-muted">
              {usingInactiveCapableEndpoint
                ? 'Showing results from a backend lookup endpoint that includes both active and inactive customers.'
                : 'Default directory uses GET /api/v1/customers (active customers only). Use Server search, Type, or City filters to also view inactive records.'}
            </p>
          </div>

          {lookupError && (
            <div className="px-5 pt-4 sm:px-6">
              <Alert variant="warning">{lookupError}</Alert>
            </div>
          )}

          {loading ? (
            <div className="space-y-3 p-5">
              {Array.from({ length: 6 }).map((_, i) => (
                <Skeleton key={i} className="h-14 w-full" />
              ))}
            </div>
          ) : filteredCustomers.length === 0 ? (
            <EmptyState
              icon={Users}
              title={hasActiveFilters ? 'No customers match filters' : 'No active customers yet'}
              description={
                hasActiveFilters
                  ? 'Try adjusting or clearing your search, type, city, or status filters.'
                  : 'Register your first wholesale, retail, or distributor customer to start creating sales orders.'
              }
              action={
                hasActiveFilters ? (
                  <Button variant="outline" size="sm" onClick={clearFilters}>
                    Clear Filters
                  </Button>
                ) : canWrite ? (
                  <Button
                    variant="primary"
                    size="sm"
                    onClick={() => setFormModal({ open: true, mode: 'create', customer: null })}
                  >
                    <Plus className="h-4 w-4" />
                    New Customer
                  </Button>
                ) : undefined
              }
            />
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="w-full min-w-[920px] border-collapse text-left text-sm">
                  <thead>
                    <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                      <th className="px-5 py-3">Customer</th>
                      <th className="px-4 py-3">Type</th>
                      <th className="px-4 py-3">Contact</th>
                      <th className="px-4 py-3">Location</th>
                      <th className="px-4 py-3 text-right">Credit Limit</th>
                      <th className="px-4 py-3 text-right">Outstanding</th>
                      <th className="px-4 py-3">Status</th>
                      <th className="px-5 py-3 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {paginatedCustomers.map((c) => {
                      const due = Number(c.outstandingBalance ?? 0);
                      return (
                        <tr key={c.id} className="transition-colors hover:bg-surface-subtle/70">
                          <td className="px-5 py-3.5">
                            <Link
                              to={`/customers/${c.id}`}
                              className="font-semibold text-ink hover:text-brand"
                            >
                              {c.customerName}
                            </Link>
                            <div className="mt-0.5 flex items-center gap-2 font-mono text-[11px] text-ink-muted">
                              <span>{c.customerCode}</span>
                              {c.gstNumber && (
                                <>
                                  <span>·</span>
                                  <span>GST: {c.gstNumber}</span>
                                </>
                              )}
                            </div>
                          </td>

                          <td className="px-4 py-3.5 whitespace-nowrap">
                            <CustomerTypeBadge type={c.customerType} />
                          </td>

                          <td className="px-4 py-3.5 text-xs whitespace-nowrap text-ink-secondary">
                            <div className="flex items-center gap-1.5 font-medium text-ink">
                              <Phone className="h-3 w-3 text-ink-muted" />
                              {c.phoneNumber}
                            </div>
                            {c.email && (
                              <div className="mt-0.5 max-w-[180px] truncate text-[11px] text-ink-muted">
                                {c.email}
                              </div>
                            )}
                          </td>

                          <td className="px-4 py-3.5 text-xs text-ink-secondary">
                            {c.city || c.state ? (
                              <span>{[c.city, c.state].filter(Boolean).join(', ')}</span>
                            ) : (
                              <span className="text-ink-muted">—</span>
                            )}
                          </td>

                          <td className="px-4 py-3.5 text-right text-xs whitespace-nowrap tabular-nums text-ink-secondary">
                            {c.creditLimit !== null && c.creditLimit !== undefined
                              ? formatCurrency(c.creditLimit)
                              : '—'}
                          </td>

                          <td
                            className={`px-4 py-3.5 text-right text-xs font-bold whitespace-nowrap tabular-nums ${
                              due > 0 ? 'text-danger' : 'text-success'
                            }`}
                          >
                            {c.outstandingBalance !== null && c.outstandingBalance !== undefined
                              ? formatCurrency(c.outstandingBalance)
                              : '—'}
                          </td>

                          <td className="px-4 py-3.5 whitespace-nowrap">
                            <CustomerStatusBadge active={Boolean(c.active)} />
                          </td>

                          <td className="px-5 py-3.5 whitespace-nowrap">
                            <div className="flex items-center justify-end gap-1">
                              <Link
                                to={`/customers/${c.id}`}
                                className="rounded-lg p-1.5 text-ink-muted transition-colors hover:bg-canvas hover:text-brand"
                                title="View customer details"
                              >
                                <Eye className="h-4 w-4" />
                              </Link>
                              {canWrite && (
                                <button
                                  type="button"
                                  onClick={() =>
                                    setFormModal({ open: true, mode: 'edit', customer: c })
                                  }
                                  className="cursor-pointer rounded-lg p-1.5 text-ink-muted transition-colors hover:bg-canvas hover:text-ink"
                                  title="Edit customer"
                                >
                                  <Pencil className="h-4 w-4" />
                                </button>
                              )}
                              {canWrite && c.active && (
                                <button
                                  type="button"
                                  onClick={() => setDeactivateTarget(c)}
                                  className="cursor-pointer rounded-lg p-1.5 text-ink-muted transition-colors hover:bg-danger-soft hover:text-danger"
                                  title="Deactivate customer"
                                >
                                  <UserMinus className="h-4 w-4" />
                                </button>
                              )}
                            </div>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>

              {/* Pagination */}
              <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line bg-surface-subtle/50 px-5 py-3 text-xs text-ink-muted sm:px-6">
                <div className="flex items-center gap-2">
                  <span>
                    Showing{' '}
                    <strong className="tabular-nums text-ink">
                      {(safePage - 1) * pageSize + 1}–
                      {Math.min(safePage * pageSize, filteredCustomers.length)}
                    </strong>{' '}
                    of <strong className="tabular-nums text-ink">{filteredCustomers.length}</strong>
                  </span>
                  <select
                    aria-label="Rows per page"
                    value={pageSize}
                    onChange={(e) => {
                      setPageSize(Number(e.target.value));
                      setPage(1);
                    }}
                    className="h-7.5 rounded-md border border-line-strong bg-white px-2 text-xs text-ink"
                  >
                    {PAGE_SIZES.map((s) => (
                      <option key={s} value={s}>
                        {s} / page
                      </option>
                    ))}
                  </select>
                </div>

                <div className="flex items-center gap-1.5">
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={safePage <= 1}
                    onClick={() => setPage((p) => Math.max(1, p - 1))}
                  >
                    <ChevronLeft className="h-3.5 w-3.5" />
                    Prev
                  </Button>
                  <span className="px-2 tabular-nums font-medium text-ink">
                    Page {safePage} / {totalPages}
                  </span>
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={safePage >= totalPages}
                    onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                  >
                    Next
                    <ChevronRight className="h-3.5 w-3.5" />
                  </Button>
                </div>
              </div>
            </>
          )}
        </Card>
      )}

      {/* Modals */}
      <CustomerFormModal
        open={formModal.open}
        mode={formModal.mode}
        customer={formModal.customer}
        onClose={() => setFormModal({ open: false, mode: 'create', customer: null })}
        onSaved={handleSaved}
      />

      <DeactivateCustomerDialog
        customer={deactivateTarget}
        onClose={() => setDeactivateTarget(null)}
        onDeactivated={handleDeactivated}
      />
    </div>
  );
}
