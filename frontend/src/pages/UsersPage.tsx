import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react';
import axios from 'axios';
import {
  CheckCircle2,
  Eye,
  EyeOff,
  KeyRound,
  Mail,
  Phone,
  Plus,
  RefreshCw,
  Search,
  ShieldCheck,
  UserCheck,
  UserCog,
  UserMinus,
  Users,
  UserX,
  X,
} from 'lucide-react';
import {
  activateUserAccount,
  createStaffUser,
  deactivateUserAccount,
  getAllUsers,
  resetUserPassword,
  updateUserRole,
} from '../api/userApi';
import { Alert } from '../components/ui/Alert';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { Skeleton } from '../components/ui/Feedback';
import { Input } from '../components/ui/Input';
import { Modal } from '../components/ui/Modal';
import { EmptyState, ErrorState } from '../components/ui/States';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { normalizeApiError } from '../lib/errors';
import { formatCount, formatDateOnly } from '../lib/format';
import {
  extractRoleNames,
  type CreateStaffPayload,
  type RoleName,
  type StaffRole,
  type UserProfile,
} from '../types/auth';

const STAFF_ROLE_OPTIONS: { value: StaffRole; label: string; desc: string }[] = [
  { value: 'MANAGER', label: 'Manager', desc: 'Operational management across mill modules' },
  { value: 'ACCOUNTANT', label: 'Accountant', desc: 'Accounting, reports, and read-only ops' },
  { value: 'OPERATOR', label: 'Operator', desc: 'Daily entries (no accounting or user admin)' },
];

type RoleFilter = 'ALL' | RoleName;
type StatusFilter = 'ALL' | 'ACTIVE' | 'INACTIVE';

const emptyStaffForm: CreateStaffPayload = {
  fullName: '',
  username: '',
  email: '',
  phoneNumber: '',
  role: 'OPERATOR',
  temporaryPassword: '',
};

const USERNAME_REGEX = /^[A-Za-z0-9._-]+$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_REGEX = /^\+?[0-9][0-9\s-]{6,18}[0-9]$/;

export default function UsersPage() {
  const { user: currentUser } = useAuth();
  const { showToast } = useToast();

  const [users, setUsers] = useState<UserProfile[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [searchInput, setSearchInput] = useState('');
  const debouncedSearch = useDebouncedValue(searchInput, 200);
  const [roleFilter, setRoleFilter] = useState<RoleFilter>('ALL');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');

  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState<CreateStaffPayload>(emptyStaffForm);
  const [showCreatePassword, setShowCreatePassword] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Partial<Record<keyof CreateStaffPayload, string>>>(
    {},
  );
  const [submittingCreate, setSubmittingCreate] = useState(false);

  const [roleTarget, setRoleTarget] = useState<UserProfile | null>(null);
  const [selectedRole, setSelectedRole] = useState<StaffRole>('OPERATOR');
  const [roleError, setRoleError] = useState<string | null>(null);
  const [submittingRole, setSubmittingRole] = useState(false);

  const [resetTarget, setResetTarget] = useState<UserProfile | null>(null);
  const [tempPassword, setTempPassword] = useState('');
  const [showResetPassword, setShowResetPassword] = useState(false);
  const [resetError, setResetError] = useState<string | null>(null);
  const [submittingReset, setSubmittingReset] = useState(false);

  const [deactivateTarget, setDeactivateTarget] = useState<UserProfile | null>(null);
  const [submittingDeactivate, setSubmittingDeactivate] = useState(false);

  const [reactivateTarget, setReactivateTarget] = useState<UserProfile | null>(null);
  const [submittingReactivate, setSubmittingReactivate] = useState(false);

  const loadUsers = useCallback(async (signal?: AbortSignal, showSpinner = false) => {
    if (showSpinner) setRefreshing(true);
    else setLoading(true);
    setError(null);
    try {
      const data = await getAllUsers(signal);
      if (!signal?.aborted) setUsers(data);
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
    void loadUsers(controller.signal);
    return () => controller.abort();
  }, [loadUsers]);

  const counts = useMemo(() => {
    const total = users.length;
    const active = users.filter((u) => u.isActive).length;
    const inactive = total - active;
    const pendingReset = users.filter((u) => u.mustChangePassword).length;
    return { total, active, inactive, pendingReset };
  }, [users]);

  const filteredUsers = useMemo(() => {
    const query = debouncedSearch.trim().toLowerCase();
    return users.filter((u) => {
      const userRoles = extractRoleNames(u);
      if (roleFilter !== 'ALL' && !userRoles.includes(roleFilter)) return false;
      if (statusFilter === 'ACTIVE' && !u.isActive) return false;
      if (statusFilter === 'INACTIVE' && u.isActive) return false;
      if (!query) return true;
      return (
        (u.fullName ?? '').toLowerCase().includes(query) ||
        u.username.toLowerCase().includes(query) ||
        u.email.toLowerCase().includes(query) ||
        (u.phoneNumber ?? '').toLowerCase().includes(query)
      );
    });
  }, [users, debouncedSearch, roleFilter, statusFilter]);

  function openCreateModal() {
    setForm(emptyStaffForm);
    setShowCreatePassword(false);
    setFormError(null);
    setFieldErrors({});
    setCreateOpen(true);
  }

  function openRoleModal(user: UserProfile) {
    const currentRoles = extractRoleNames(user);
    const staffMatch = currentRoles.find(
      (r): r is StaffRole => r === 'MANAGER' || r === 'ACCOUNTANT' || r === 'OPERATOR',
    );
    setSelectedRole(staffMatch ?? 'OPERATOR');
    setRoleError(null);
    setRoleTarget(user);
  }

  function validateCreate(): boolean {
    const errors: typeof fieldErrors = {};
    const name = form.fullName.trim();
    const uname = form.username.trim();
    const mail = form.email.trim();
    const phone = form.phoneNumber.trim();

    if (name.length < 2 || name.length > 100) {
      errors.fullName = 'Full name must be between 2 and 100 characters.';
    }
    if (uname.length < 3 || uname.length > 50) {
      errors.username = 'Username must be between 3 and 50 characters.';
    } else if (!USERNAME_REGEX.test(uname)) {
      errors.username = 'Use only letters, numbers, dots, underscores, or hyphens.';
    }
    if (!EMAIL_REGEX.test(mail)) {
      errors.email = 'Enter a valid email address.';
    }
    if (!PHONE_REGEX.test(phone)) {
      errors.phoneNumber = 'Enter a valid phone number (8–20 digits, optional leading +).';
    }
    if (form.temporaryPassword.length < 8 || form.temporaryPassword.length > 128) {
      errors.temporaryPassword = 'Temporary password must be between 8 and 128 characters.';
    }

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  }

  async function handleCreateSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submittingCreate) return;
    setFormError(null);
    if (!validateCreate()) return;

    setSubmittingCreate(true);
    try {
      const created = await createStaffUser({
        ...form,
        fullName: form.fullName.trim(),
        username: form.username.trim(),
        email: form.email.trim(),
        phoneNumber: form.phoneNumber.trim(),
      });
      setUsers((prev) => [created, ...prev.filter((u) => u.id !== created.id)]);
      setCreateOpen(false);
      showToast({
        title: 'Staff account created',
        description: `${created.username} must change their temporary password on first login.`,
        variant: 'success',
      });
    } catch (err) {
      const normalized = normalizeApiError(err);
      if (normalized.fieldErrors) {
        setFieldErrors((prev) => ({
          ...prev,
          ...(normalized.fieldErrors as Partial<Record<keyof CreateStaffPayload, string>>),
        }));
      }
      setFormError(normalized.message);
    } finally {
      setSubmittingCreate(false);
    }
  }

  async function handleRoleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!roleTarget || submittingRole) return;
    setRoleError(null);
    setSubmittingRole(true);
    try {
      const updated = await updateUserRole(roleTarget.id, selectedRole);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      setRoleTarget(null);
      showToast({
        title: 'Role updated',
        description: `${updated.username} is now assigned the ${selectedRole} role.`,
        variant: 'success',
      });
    } catch (err) {
      setRoleError(normalizeApiError(err).message);
    } finally {
      setSubmittingRole(false);
    }
  }

  async function handleResetSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!resetTarget || submittingReset) return;
    if (tempPassword.length < 8 || tempPassword.length > 128) {
      setResetError('Temporary password must be between 8 and 128 characters.');
      return;
    }
    setResetError(null);
    setSubmittingReset(true);
    try {
      await resetUserPassword(resetTarget.id, tempPassword);
      setUsers((prev) =>
        prev.map((u) => (u.id === resetTarget.id ? { ...u, mustChangePassword: true } : u)),
      );
      showToast({
        title: 'Password reset',
        description: `${resetTarget.username} will be required to change this password on next login.`,
        variant: 'success',
      });
      setResetTarget(null);
      setTempPassword('');
    } catch (err) {
      setResetError(normalizeApiError(err).message);
    } finally {
      setSubmittingReset(false);
    }
  }

  async function handleConfirmDeactivate() {
    if (!deactivateTarget || submittingDeactivate) return;
    setSubmittingDeactivate(true);
    try {
      const updated = await deactivateUserAccount(deactivateTarget.id);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      showToast({
        title: 'Account deactivated',
        description: `${updated.username} can no longer sign in.`,
        variant: 'success',
      });
      setDeactivateTarget(null);
    } catch (err) {
      showToast({
        title: 'Could not deactivate account',
        description: normalizeApiError(err).message,
        variant: 'error',
      });
    } finally {
      setSubmittingDeactivate(false);
    }
  }

  async function handleConfirmReactivate() {
    if (!reactivateTarget || submittingReactivate) return;
    setSubmittingReactivate(true);
    try {
      const updated = await activateUserAccount(reactivateTarget.id);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
      showToast({
        title: 'Account reactivated',
        description: `${updated.username} is active again and can sign in.`,
        variant: 'success',
      });
      setReactivateTarget(null);
    } catch (err) {
      showToast({
        title: 'Could not reactivate account',
        description: normalizeApiError(err).message,
        variant: 'error',
      });
    } finally {
      setSubmittingReactivate(false);
    }
  }

  const hasFilters = Boolean(searchInput.trim()) || roleFilter !== 'ALL' || statusFilter !== 'ALL';

  return (
    <div className="animate-fade-in space-y-6">
      <section className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">Administration</p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink sm:text-[26px]">
            Staff &amp; User Management
          </h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Provision MANAGER, ACCOUNTANT, and OPERATOR accounts. New and reset staff must change
            their temporary password on login.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <Button
            variant="outline"
            size="md"
            onClick={() => void loadUsers(undefined, true)}
            isLoading={refreshing}
          >
            {!refreshing && <RefreshCw className="h-4 w-4" />}
            Refresh
          </Button>
          <Button variant="primary" size="md" onClick={openCreateModal}>
            <Plus className="h-4 w-4" />
            Create Staff Account
          </Button>
        </div>
      </section>

      {/* Summary KPIs */}
      <section className="grid grid-cols-2 gap-3.5 lg:grid-cols-4">
        <Card className="p-4 sm:p-5">
          <div className="flex items-center justify-between gap-2">
            <div>
              <p className="text-[11px] font-semibold tracking-wide text-ink-muted uppercase">
                Total Users
              </p>
              {loading ? (
                <Skeleton className="mt-2 h-7 w-12" />
              ) : (
                <p className="tabular-nums mt-1.5 text-2xl font-bold text-ink">
                  {formatCount(counts.total)}
                </p>
              )}
            </div>
            <div className="flex h-9.5 w-9.5 items-center justify-center rounded-xl bg-brand-soft text-brand">
              <Users className="h-4.5 w-4.5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-center justify-between gap-2">
            <div>
              <p className="text-[11px] font-semibold tracking-wide text-ink-muted uppercase">
                Active
              </p>
              {loading ? (
                <Skeleton className="mt-2 h-7 w-12" />
              ) : (
                <p className="tabular-nums mt-1.5 text-2xl font-bold text-success">
                  {formatCount(counts.active)}
                </p>
              )}
            </div>
            <div className="flex h-9.5 w-9.5 items-center justify-center rounded-xl bg-success-soft text-success">
              <CheckCircle2 className="h-4.5 w-4.5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-center justify-between gap-2">
            <div>
              <p className="text-[11px] font-semibold tracking-wide text-ink-muted uppercase">
                Inactive
              </p>
              {loading ? (
                <Skeleton className="mt-2 h-7 w-12" />
              ) : (
                <p className="tabular-nums mt-1.5 text-2xl font-bold text-ink-secondary">
                  {formatCount(counts.inactive)}
                </p>
              )}
            </div>
            <div className="flex h-9.5 w-9.5 items-center justify-center rounded-xl bg-canvas text-ink-muted">
              <UserX className="h-4.5 w-4.5" />
            </div>
          </div>
        </Card>

        <Card className="p-4 sm:p-5">
          <div className="flex items-center justify-between gap-2">
            <div>
              <p className="text-[11px] font-semibold tracking-wide text-ink-muted uppercase">
                Password Pending
              </p>
              {loading ? (
                <Skeleton className="mt-2 h-7 w-12" />
              ) : (
                <p className="tabular-nums mt-1.5 text-2xl font-bold text-warning">
                  {formatCount(counts.pendingReset)}
                </p>
              )}
            </div>
            <div className="flex h-9.5 w-9.5 items-center justify-center rounded-xl bg-warning-soft text-warning">
              <KeyRound className="h-4.5 w-4.5" />
            </div>
          </div>
        </Card>
      </section>

      <Card className="overflow-hidden">
        {/* Toolbar: Search, Role Filter, Status Filter */}
        <div className="flex flex-col gap-3 border-b border-line px-4 py-4 sm:px-6 lg:flex-row lg:items-center lg:justify-between">
          <div className="relative w-full lg:max-w-sm">
            <Search className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-ink-muted" />
            <input
              type="search"
              aria-label="Search staff by name, username, email, or phone"
              placeholder="Search name, username, email, or phone…"
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
              className="block h-10 w-full rounded-lg border border-line-strong bg-white pr-9 pl-9 text-sm text-ink placeholder:text-ink-muted focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
            />
            {searchInput && (
              <button
                type="button"
                onClick={() => setSearchInput('')}
                className="absolute top-1/2 right-2.5 -translate-y-1/2 cursor-pointer rounded p-0.5 text-ink-muted hover:bg-canvas hover:text-ink"
                aria-label="Clear search"
              >
                <X className="h-3.5 w-3.5" />
              </button>
            )}
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <select
              aria-label="Filter by role"
              value={roleFilter}
              onChange={(e) => setRoleFilter(e.target.value as RoleFilter)}
              className="h-9 cursor-pointer rounded-lg border border-line-strong bg-white px-2.5 text-xs font-medium text-ink-secondary focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
            >
              <option value="ALL">All Roles</option>
              <option value="MANAGER">Manager</option>
              <option value="ACCOUNTANT">Accountant</option>
              <option value="OPERATOR">Operator</option>
              <option value="ADMIN">Admin</option>
              <option value="FARMER">Farmer Portal</option>
            </select>

            <div
              role="group"
              aria-label="Filter by account status"
              className="inline-flex rounded-lg border border-line bg-canvas p-0.5"
            >
              {(
                [
                  { key: 'ALL', label: 'All' },
                  { key: 'ACTIVE', label: 'Active' },
                  { key: 'INACTIVE', label: 'Inactive' },
                ] as { key: StatusFilter; label: string }[]
              ).map((option) => (
                <button
                  key={option.key}
                  type="button"
                  onClick={() => setStatusFilter(option.key)}
                  className={`cursor-pointer rounded-md px-2.5 py-1.5 text-xs font-semibold transition-colors ${
                    statusFilter === option.key
                      ? 'bg-white text-brand-dark shadow-xs'
                      : 'text-ink-secondary hover:text-ink'
                  }`}
                >
                  {option.label}
                </button>
              ))}
            </div>
          </div>
        </div>

        {loading ? (
          <div className="space-y-3 p-6">
            {Array.from({ length: 5 }).map((_, i) => (
              <Skeleton key={i} className="h-12 w-full" />
            ))}
          </div>
        ) : error ? (
          <ErrorState
            title="Could not load user accounts"
            message={error}
            onRetry={() => void loadUsers()}
          />
        ) : filteredUsers.length === 0 ? (
          <EmptyState
            icon={Users}
            title={hasFilters ? 'No matching users found' : 'No users found'}
            description={
              hasFilters
                ? 'Try clearing your search or adjusting the role/status filters.'
                : 'Create your first staff account using the button above.'
            }
            action={
              hasFilters ? (
                <Button
                  variant="outline"
                  size="sm"
                  onClick={() => {
                    setSearchInput('');
                    setRoleFilter('ALL');
                    setStatusFilter('ALL');
                  }}
                >
                  Clear filters
                </Button>
              ) : undefined
            }
          />
        ) : (
          <>
            {/* Desktop Table */}
            <div className="hidden overflow-x-auto md:block">
              <table className="w-full min-w-[860px] border-collapse text-left text-sm">
                <thead>
                  <tr className="border-b border-line bg-surface-subtle text-[11px] font-semibold tracking-wider text-ink-muted uppercase">
                    <th className="px-5 py-3.5">User</th>
                    <th className="px-4 py-3.5">Contact</th>
                    <th className="px-4 py-3.5">Role</th>
                    <th className="px-4 py-3.5">Status</th>
                    <th className="px-4 py-3.5">Password State</th>
                    <th className="px-4 py-3.5">Created</th>
                    <th className="px-5 py-3.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {filteredUsers.map((u) => {
                    const userRoles = extractRoleNames(u);
                    const isSelf = currentUser?.id === u.id;
                    const isAdmin = userRoles.includes('ADMIN');
                    const isFarmer = userRoles.includes('FARMER');
                    const canManageStaff = !isAdmin && !isFarmer;

                    return (
                      <tr key={u.id} className="transition-colors hover:bg-surface-subtle/80">
                        <td className="px-5 py-3.5">
                          <p className="font-semibold text-ink">{u.fullName || u.username}</p>
                          <p className="font-mono text-xs text-ink-muted">@{u.username}</p>
                        </td>
                        <td className="px-4 py-3.5 text-xs text-ink-secondary">
                          <p className="flex items-center gap-1.5">
                            <Mail className="h-3.5 w-3.5 text-ink-muted" />
                            {u.email}
                          </p>
                          {u.phoneNumber && (
                            <p className="tabular-nums mt-0.5 flex items-center gap-1.5">
                              <Phone className="h-3.5 w-3.5 text-ink-muted" />
                              {u.phoneNumber}
                            </p>
                          )}
                        </td>
                        <td className="px-4 py-3.5">
                          <div className="flex flex-wrap gap-1">
                            {userRoles.map((r) => (
                              <Badge
                                key={r}
                                variant={r === 'ADMIN' ? 'grain' : r === 'FARMER' ? 'info' : 'brand'}
                              >
                                <ShieldCheck className="h-3 w-3" />
                                {r}
                              </Badge>
                            ))}
                          </div>
                        </td>
                        <td className="px-4 py-3.5">
                          <Badge variant={u.isActive ? 'success' : 'neutral'}>
                            {u.isActive ? 'Active' : 'Inactive'}
                          </Badge>
                        </td>
                        <td className="px-4 py-3.5">
                          {isFarmer ? (
                            <span className="text-xs text-ink-muted">OTP only</span>
                          ) : u.mustChangePassword ? (
                            <Badge variant="warning">Change required</Badge>
                          ) : (
                            <span className="text-xs text-ink-muted">Up to date</span>
                          )}
                        </td>
                        <td className="tabular-nums px-4 py-3.5 text-xs text-ink-muted whitespace-nowrap">
                          {formatDateOnly(u.createdAt)}
                        </td>
                        <td className="px-5 py-3.5">
                          <div className="flex items-center justify-end gap-1.5">
                            {canManageStaff && (
                              <>
                                <Button
                                  variant="outline"
                                  size="sm"
                                  onClick={() => openRoleModal(u)}
                                  title="Change staff role"
                                >
                                  <UserCog className="h-3.5 w-3.5" />
                                  Role
                                </Button>
                                <Button
                                  variant="outline"
                                  size="sm"
                                  onClick={() => {
                                    setResetTarget(u);
                                    setTempPassword('');
                                    setShowResetPassword(false);
                                    setResetError(null);
                                  }}
                                  title="Reset temporary password"
                                >
                                  <KeyRound className="h-3.5 w-3.5" />
                                  Reset
                                </Button>
                              </>
                            )}
                            {!isSelf && !isAdmin && (u.isActive ? (
                              <Button
                                variant="ghost"
                                size="sm"
                                className="text-danger hover:bg-danger-soft hover:text-danger"
                                onClick={() => setDeactivateTarget(u)}
                                title="Deactivate account"
                                aria-label={`Deactivate ${u.username}`}
                              >
                                <UserMinus className="h-3.5 w-3.5" />
                              </Button>
                            ) : (
                              <Button
                                variant="outline"
                                size="sm"
                                className="border-emerald-200 text-success hover:bg-success-soft"
                                onClick={() => setReactivateTarget(u)}
                                title="Reactivate account"
                                aria-label={`Reactivate ${u.username}`}
                              >
                                <UserCheck className="h-3.5 w-3.5" />
                                Reactivate
                              </Button>
                            ))}
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>

            {/* Mobile Card Layout */}
            <div className="divide-y divide-line md:hidden">
              {filteredUsers.map((u) => {
                const userRoles = extractRoleNames(u);
                const isSelf = currentUser?.id === u.id;
                const isAdmin = userRoles.includes('ADMIN');
                const isFarmer = userRoles.includes('FARMER');
                const canManageStaff = !isAdmin && !isFarmer;

                return (
                  <div key={u.id} className="space-y-3 p-4">
                    <div className="flex items-start justify-between gap-3">
                      <div className="min-w-0">
                        <p className="truncate text-sm font-bold text-ink">
                          {u.fullName || u.username}
                        </p>
                        <p className="font-mono text-xs text-ink-muted">@{u.username}</p>
                      </div>
                      <Badge variant={u.isActive ? 'success' : 'neutral'}>
                        {u.isActive ? 'Active' : 'Inactive'}
                      </Badge>
                    </div>

                    <div className="flex flex-wrap items-center gap-1.5">
                      {userRoles.map((r) => (
                        <Badge
                          key={r}
                          variant={r === 'ADMIN' ? 'grain' : r === 'FARMER' ? 'info' : 'brand'}
                        >
                          {r}
                        </Badge>
                      ))}
                      {!isFarmer && u.mustChangePassword && (
                        <Badge variant="warning">Change required</Badge>
                      )}
                    </div>

                    <div className="space-y-1 text-xs text-ink-secondary">
                      <p className="truncate">{u.email}</p>
                      {u.phoneNumber && <p className="tabular-nums">{u.phoneNumber}</p>}
                    </div>

                    {(canManageStaff || (!isSelf && !isAdmin)) && (
                      <div className="flex flex-wrap items-center gap-1.5 pt-1">
                        {canManageStaff && (
                          <>
                            <Button variant="outline" size="sm" onClick={() => openRoleModal(u)}>
                              <UserCog className="h-3.5 w-3.5" />
                              Role
                            </Button>
                            <Button
                              variant="outline"
                              size="sm"
                              onClick={() => {
                                setResetTarget(u);
                                setTempPassword('');
                                setShowResetPassword(false);
                                setResetError(null);
                              }}
                            >
                              <KeyRound className="h-3.5 w-3.5" />
                              Reset
                            </Button>
                          </>
                        )}
                        {!isSelf && !isAdmin && (u.isActive ? (
                          <Button
                            variant="ghost"
                            size="sm"
                            className="text-danger hover:bg-danger-soft hover:text-danger"
                            onClick={() => setDeactivateTarget(u)}
                          >
                            <UserMinus className="h-3.5 w-3.5" />
                            Deactivate
                          </Button>
                        ) : (
                          <Button
                            variant="outline"
                            size="sm"
                            className="border-emerald-200 text-success hover:bg-success-soft"
                            onClick={() => setReactivateTarget(u)}
                          >
                            <UserCheck className="h-3.5 w-3.5" />
                            Reactivate
                          </Button>
                        ))}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>

            <div className="flex flex-wrap items-center justify-between gap-2 border-t border-line bg-surface-subtle px-5 py-3 text-xs text-ink-muted sm:px-6">
              <span>
                Showing <strong className="text-ink">{filteredUsers.length}</strong> of{' '}
                <strong className="text-ink">{users.length}</strong> accounts
              </span>
              <span>Only MANAGER, ACCOUNTANT, and OPERATOR roles may be managed</span>
            </div>
          </>
        )}
      </Card>

      {/* Create Staff Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        size="md"
        disableClose={submittingCreate}
        title="Create Staff Account"
        subtitle="Only MANAGER, ACCOUNTANT, and OPERATOR roles can be created here."
        footer={
          <>
            <Button
              variant="outline"
              onClick={() => setCreateOpen(false)}
              disabled={submittingCreate}
            >
              Cancel
            </Button>
            <Button type="submit" form="create-staff-form" isLoading={submittingCreate}>
              {submittingCreate ? 'Creating…' : 'Create Account'}
            </Button>
          </>
        }
      >
        <form id="create-staff-form" onSubmit={handleCreateSubmit} noValidate className="space-y-4">
          {formError && (
            <Alert variant="error" title="Could not create account">
              {formError}
            </Alert>
          )}

          <Input
            label="Full Name *"
            autoFocus
            value={form.fullName}
            onChange={(e) => {
              setForm((p) => ({ ...p, fullName: e.target.value }));
              if (fieldErrors.fullName) setFieldErrors((p) => ({ ...p, fullName: undefined }));
            }}
            error={fieldErrors.fullName}
            leftIcon={<UserCheck className="h-4 w-4" />}
            disabled={submittingCreate}
          />

          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <Input
              label="Username *"
              value={form.username}
              onChange={(e) => {
                setForm((p) => ({ ...p, username: e.target.value }));
                if (fieldErrors.username) setFieldErrors((p) => ({ ...p, username: undefined }));
              }}
              error={fieldErrors.username}
              disabled={submittingCreate}
            />
            <Input
              label="Phone Number *"
              type="tel"
              value={form.phoneNumber}
              onChange={(e) => {
                setForm((p) => ({ ...p, phoneNumber: e.target.value }));
                if (fieldErrors.phoneNumber) {
                  setFieldErrors((p) => ({ ...p, phoneNumber: undefined }));
                }
              }}
              error={fieldErrors.phoneNumber}
              placeholder="+91 9876543210"
              disabled={submittingCreate}
            />
          </div>

          <Input
            label="Email Address *"
            type="email"
            value={form.email}
            onChange={(e) => {
              setForm((p) => ({ ...p, email: e.target.value }));
              if (fieldErrors.email) setFieldErrors((p) => ({ ...p, email: undefined }));
            }}
            error={fieldErrors.email}
            disabled={submittingCreate}
          />

          <div className="space-y-1.5">
            <label
              htmlFor="create-staff-role"
              className="block text-xs font-semibold tracking-wide text-ink-secondary"
            >
              Staff Role *
            </label>
            <select
              id="create-staff-role"
              value={form.role}
              onChange={(e) => setForm((p) => ({ ...p, role: e.target.value as StaffRole }))}
              disabled={submittingCreate}
              className="block h-10.5 w-full cursor-pointer rounded-lg border border-line-strong bg-white px-3 text-sm text-ink focus:border-brand focus:outline-none focus:ring-2 focus:ring-brand/15"
            >
              {STAFF_ROLE_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label} — {opt.desc}
                </option>
              ))}
            </select>
          </div>

          <Input
            label="Initial Temporary Password *"
            type={showCreatePassword ? 'text' : 'password'}
            value={form.temporaryPassword}
            onChange={(e) => {
              setForm((p) => ({ ...p, temporaryPassword: e.target.value }));
              if (fieldErrors.temporaryPassword) {
                setFieldErrors((p) => ({ ...p, temporaryPassword: undefined }));
              }
            }}
            error={fieldErrors.temporaryPassword}
            hint="Minimum 8 characters. Staff must change this password upon first sign-in."
            leftIcon={<KeyRound className="h-4 w-4" />}
            rightElement={
              <button
                type="button"
                onClick={() => setShowCreatePassword((prev) => !prev)}
                className="flex h-7 w-7 cursor-pointer items-center justify-center rounded-md text-ink-muted hover:bg-canvas hover:text-ink"
                aria-label={showCreatePassword ? 'Hide password' : 'Show password'}
              >
                {showCreatePassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            }
            disabled={submittingCreate}
          />
        </form>
      </Modal>

      {/* Change Role Modal */}
      <Modal
        open={Boolean(roleTarget)}
        onClose={() => setRoleTarget(null)}
        size="sm"
        disableClose={submittingRole}
        title="Change Staff Role"
        subtitle={
          roleTarget ? `Select a permitted staff role for @${roleTarget.username}.` : undefined
        }
        footer={
          <>
            <Button
              variant="outline"
              onClick={() => setRoleTarget(null)}
              disabled={submittingRole}
            >
              Cancel
            </Button>
            <Button type="submit" form="change-role-form" isLoading={submittingRole}>
              Save Role
            </Button>
          </>
        }
      >
        <form id="change-role-form" onSubmit={handleRoleSubmit} className="space-y-4">
          {roleError && <Alert variant="error">{roleError}</Alert>}
          <div className="space-y-2">
            {STAFF_ROLE_OPTIONS.map((opt) => (
              <label
                key={opt.value}
                className={`flex cursor-pointer items-start gap-3 rounded-xl border p-3 transition-colors ${
                  selectedRole === opt.value
                    ? 'border-brand bg-brand-soft/50'
                    : 'border-line hover:bg-surface-subtle'
                }`}
              >
                <input
                  type="radio"
                  name="staffRole"
                  value={opt.value}
                  checked={selectedRole === opt.value}
                  onChange={() => setSelectedRole(opt.value)}
                  className="mt-1 accent-brand"
                />
                <div>
                  <p className="text-sm font-semibold text-ink">{opt.label}</p>
                  <p className="text-xs text-ink-secondary">{opt.desc}</p>
                </div>
              </label>
            ))}
          </div>
        </form>
      </Modal>

      {/* Reset Password Modal */}
      <Modal
        open={Boolean(resetTarget)}
        onClose={() => setResetTarget(null)}
        size="sm"
        disableClose={submittingReset}
        title="Reset Staff Password"
        subtitle={
          resetTarget ? `Set a temporary password for @${resetTarget.username}.` : undefined
        }
        footer={
          <>
            <Button
              variant="outline"
              onClick={() => setResetTarget(null)}
              disabled={submittingReset}
            >
              Cancel
            </Button>
            <Button type="submit" form="reset-password-form" isLoading={submittingReset}>
              Reset Password
            </Button>
          </>
        }
      >
        <form id="reset-password-form" onSubmit={handleResetSubmit} className="space-y-4">
          {resetError && <Alert variant="error">{resetError}</Alert>}
          <Input
            label="New Temporary Password *"
            type={showResetPassword ? 'text' : 'password'}
            autoFocus
            value={tempPassword}
            onChange={(e) => {
              setTempPassword(e.target.value);
              if (resetError) setResetError(null);
            }}
            hint="All active sessions for this user will be revoked immediately."
            leftIcon={<KeyRound className="h-4 w-4" />}
            rightElement={
              <button
                type="button"
                onClick={() => setShowResetPassword((prev) => !prev)}
                className="flex h-7 w-7 cursor-pointer items-center justify-center rounded-md text-ink-muted hover:bg-canvas hover:text-ink"
                aria-label={showResetPassword ? 'Hide password' : 'Show password'}
              >
                {showResetPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            }
            disabled={submittingReset}
          />
        </form>
      </Modal>

      {/* Deactivate Confirmation */}
      <ConfirmDialog
        open={Boolean(deactivateTarget)}
        onClose={() => setDeactivateTarget(null)}
        onConfirm={() => void handleConfirmDeactivate()}
        isLoading={submittingDeactivate}
        title="Deactivate staff account?"
        confirmLabel="Deactivate Account"
        description={
          deactivateTarget && (
            <p>
              <strong className="text-ink">@{deactivateTarget.username}</strong> will immediately
              lose access and all active refresh tokens will be revoked.
            </p>
          )
        }
      />

      {/* Reactivate Confirmation */}
      <ConfirmDialog
        open={Boolean(reactivateTarget)}
        onClose={() => setReactivateTarget(null)}
        onConfirm={() => void handleConfirmReactivate()}
        isLoading={submittingReactivate}
        variant="warning"
        title="Reactivate staff account?"
        confirmLabel={submittingReactivate ? 'Reactivating…' : 'Reactivate Account'}
        description={
          reactivateTarget && (
            <div className="space-y-2.5">
              <p>
                Reactivate{' '}
                <strong className="text-ink">
                  {reactivateTarget.fullName || reactivateTarget.username}
                </strong>{' '}
                (<span className="font-mono text-xs text-ink">@{reactivateTarget.username}</span>)
                with role{' '}
                <strong className="text-ink">
                  {extractRoleNames(reactivateTarget).join(', ') || 'USER'}
                </strong>
                ?
              </p>
              <p className="rounded-lg border border-[#cde0d8] bg-brand-soft/60 px-3 py-2 text-xs text-brand-dark">
                This account will regain access using its existing credentials and role. Previous
                sessions and revoked refresh tokens remain invalid, and any pending password change
                requirement is preserved.
              </p>
            </div>
          )
        }
      />
    </div>
  );
}
