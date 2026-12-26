import { useState, type FormEvent } from 'react';
import { CheckCircle2, KeyRound, Mail, Phone, RefreshCw, ShieldCheck, UserCheck } from 'lucide-react';
import { useNavigate } from 'react-router-dom';
import { changePasswordRequest } from '../api/authApi';
import { Alert } from '../components/ui/Alert';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card, CardBody, CardHeader } from '../components/ui/Card';
import { Input } from '../components/ui/Input';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatDateTime } from '../lib/format';

export default function ProfilePage() {
  const { user, roles, refreshProfile, invalidateLocalSession } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [refreshing, setRefreshing] = useState(false);
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<{
    currentPassword?: string;
    newPassword?: string;
    confirmPassword?: string;
  }>({});

  async function handleRefreshProfile() {
    setRefreshing(true);
    try {
      await refreshProfile();
      showToast({
        title: 'Profile refreshed',
        description: 'Latest account details loaded from the backend.',
        variant: 'success',
      });
    } catch (err) {
      showToast({
        title: 'Refresh failed',
        description: normalizeApiError(err).message,
        variant: 'error',
      });
    } finally {
      setRefreshing(false);
    }
  }

  function validate(): boolean {
    const errors: typeof fieldErrors = {};
    if (!currentPassword) {
      errors.currentPassword = 'Enter your current password.';
    }
    if (!newPassword) {
      errors.newPassword = 'Enter a new password.';
    } else if (newPassword.length < 8) {
      errors.newPassword = 'New password must be at least 8 characters long.';
    } else if (newPassword === currentPassword) {
      errors.newPassword = 'New password must differ from your current password.';
    }
    if (confirmPassword !== newPassword) {
      errors.confirmPassword = 'Passwords do not match.';
    }
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  }

  async function handlePasswordSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) return;
    setFormError(null);
    if (!validate()) return;

    setSubmitting(true);
    try {
      const msg = await changePasswordRequest({ currentPassword, newPassword });
      showToast({
        title: 'Password updated',
        description: `${msg}. Please sign in with your new password.`,
        variant: 'success',
      });
      // Backend revokes all refresh tokens after password change.
      invalidateLocalSession(false);
      navigate('/login', { replace: true });
    } catch (err) {
      setFormError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="animate-fade-in space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-semibold tracking-wider text-brand uppercase">Account</p>
          <h1 className="mt-1 text-2xl font-bold tracking-tight text-ink">
            Profile &amp; Security
          </h1>
          <p className="mt-1 text-sm text-ink-secondary">
            Review your active session identity, assigned roles, and update your password.
          </p>
        </div>

        <Button
          variant="outline"
          size="sm"
          onClick={() => void handleRefreshProfile()}
          isLoading={refreshing}
        >
          <RefreshCw className={`h-3.5 w-3.5 ${refreshing ? 'hidden' : ''}`} />
          Sync from server
        </Button>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Account Details Card */}
        <Card className="lg:col-span-5">
          <CardHeader title="User Profile" subtitle="Fetched from GET /api/v1/auth/me" />
          <CardBody className="space-y-5">
            <div className="flex items-center gap-4">
              <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-brand text-lg font-bold text-white shadow-xs">
                {(user?.fullName?.trim() || user?.username || 'U').slice(0, 2).toUpperCase()}
              </div>
              <div className="min-w-0">
                <p className="truncate text-base font-bold text-ink">
                  {user?.fullName?.trim() || user?.username}
                </p>
                <p className="truncate font-mono text-xs text-ink-muted">@{user?.username}</p>
                <div className="mt-1.5 flex flex-wrap gap-1.5">
                  {roles.map((role) => (
                    <Badge key={role} variant={role === 'ADMIN' ? 'grain' : 'brand'}>
                      <ShieldCheck className="h-3 w-3" />
                      {role}
                    </Badge>
                  ))}
                </div>
              </div>
            </div>

            <div className="divide-y divide-line border-t border-line pt-2 text-sm">
              <div className="flex items-center justify-between gap-4 py-3">
                <span className="inline-flex items-center gap-2 text-ink-secondary">
                  <Mail className="h-4 w-4 text-ink-muted" />
                  Email
                </span>
                <span className="truncate font-medium text-ink">{user?.email || '—'}</span>
              </div>
              <div className="flex items-center justify-between gap-4 py-3">
                <span className="inline-flex items-center gap-2 text-ink-secondary">
                  <Phone className="h-4 w-4 text-ink-muted" />
                  Phone
                </span>
                <span className="tabular-nums font-medium text-ink">
                  {user?.phoneNumber || 'Not set'}
                </span>
              </div>
              <div className="flex items-center justify-between gap-4 py-3">
                <span className="inline-flex items-center gap-2 text-ink-secondary">
                  <UserCheck className="h-4 w-4 text-ink-muted" />
                  Status
                </span>
                <Badge variant={user?.isActive ? 'success' : 'danger'}>
                  <CheckCircle2 className="h-3 w-3" />
                  {user?.isActive ? 'Active' : 'Inactive'}
                </Badge>
              </div>
              <div className="flex items-center justify-between gap-4 py-3">
                <span className="text-ink-secondary">Account Created</span>
                <span className="tabular-nums text-xs font-medium text-ink">
                  {formatDateTime(user?.createdAt)}
                </span>
              </div>
              <div className="flex items-center justify-between gap-4 py-3">
                <span className="text-ink-secondary">Password Changed</span>
                <span className="tabular-nums text-xs font-medium text-ink">
                  {formatDateTime(user?.passwordChangedAt)}
                </span>
              </div>
            </div>
          </CardBody>
        </Card>

        {/* Change Password Card */}
        <Card className="lg:col-span-7">
          <CardHeader
            title="Change Password"
            subtitle="Updating your password revokes all active refresh tokens and requires re-login."
          />
          <CardBody>
            <form onSubmit={handlePasswordSubmit} noValidate className="space-y-4 max-w-md">
              {formError && (
                <Alert variant="error" title="Could not change password">
                  {formError}
                </Alert>
              )}

              <Input
                label="Current Password"
                type="password"
                autoComplete="current-password"
                value={currentPassword}
                onChange={(e) => {
                  setCurrentPassword(e.target.value);
                  if (fieldErrors.currentPassword) {
                    setFieldErrors((prev) => ({ ...prev, currentPassword: undefined }));
                  }
                }}
                error={fieldErrors.currentPassword}
                leftIcon={<KeyRound className="h-4 w-4" />}
                disabled={submitting}
              />

              <Input
                label="New Password"
                type="password"
                autoComplete="new-password"
                value={newPassword}
                onChange={(e) => {
                  setNewPassword(e.target.value);
                  if (fieldErrors.newPassword) {
                    setFieldErrors((prev) => ({ ...prev, newPassword: undefined }));
                  }
                }}
                error={fieldErrors.newPassword}
                hint="Use at least 8 characters with a mix of letters, numbers, and symbols."
                leftIcon={<KeyRound className="h-4 w-4" />}
                disabled={submitting}
              />

              <Input
                label="Confirm New Password"
                type="password"
                autoComplete="new-password"
                value={confirmPassword}
                onChange={(e) => {
                  setConfirmPassword(e.target.value);
                  if (fieldErrors.confirmPassword) {
                    setFieldErrors((prev) => ({ ...prev, confirmPassword: undefined }));
                  }
                }}
                error={fieldErrors.confirmPassword}
                leftIcon={<KeyRound className="h-4 w-4" />}
                disabled={submitting}
              />

              <div className="pt-2">
                <Button type="submit" variant="primary" isLoading={submitting}>
                  {submitting ? 'Updating password…' : 'Update password'}
                </Button>
              </div>
            </form>
          </CardBody>
        </Card>
      </div>
    </div>
  );
}
