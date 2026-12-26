import { useState, type FormEvent } from 'react';
import { KeyRound, LogOut, ShieldAlert } from 'lucide-react';
import { Navigate, useNavigate } from 'react-router-dom';
import { changePasswordRequest } from '../api/authApi';
import { Alert } from '../components/ui/Alert';
import { BrandLogo } from '../components/ui/BrandLogo';
import { Button } from '../components/ui/Button';
import { FullPageLoader } from '../components/ui/Feedback';
import { Input } from '../components/ui/Input';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';

export default function ForcePasswordChangePage() {
  const { user, isAuthenticated, isInitializing, logout, invalidateLocalSession } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<{
    currentPassword?: string;
    newPassword?: string;
    confirmPassword?: string;
  }>({});

  if (isInitializing) {
    return <FullPageLoader message="Verifying your session…" />;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }

  if (!user?.mustChangePassword) {
    return <Navigate to="/dashboard" replace />;
  }

  function validate(): boolean {
    const errors: typeof fieldErrors = {};
    if (!currentPassword) {
      errors.currentPassword = 'Enter the temporary password provided by your administrator.';
    }
    if (!newPassword) {
      errors.newPassword = 'Enter a new password.';
    } else if (newPassword.length < 8) {
      errors.newPassword = 'New password must be at least 8 characters long.';
    } else if (newPassword === currentPassword) {
      errors.newPassword = 'New password must be different from your temporary password.';
    }
    if (confirmPassword !== newPassword) {
      errors.confirmPassword = 'Passwords do not match.';
    }
    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting) return;
    setError(null);
    if (!validate()) return;

    setSubmitting(true);
    try {
      await changePasswordRequest({ currentPassword, newPassword });
      showToast({
        title: 'Password updated',
        description: 'Please sign in with your new password to continue.',
        variant: 'success',
      });
      invalidateLocalSession(false);
      navigate('/login', { replace: true, state: { username: user?.username } });
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleSignOut() {
    await logout();
    navigate('/login', { replace: true });
  }

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-canvas px-4 py-10">
      <div className="animate-fade-in-up w-full max-w-[440px]">
        <div className="mb-6 flex items-center justify-center gap-3">
          <BrandLogo className="h-9.5 w-9.5" variant="dark" />
          <div>
            <p className="text-base font-bold tracking-tight text-ink">RiceMill ERP</p>
            <p className="text-[11px] font-medium tracking-wider text-ink-muted uppercase">
              Security Update Required
            </p>
          </div>
        </div>

        <div className="rounded-2xl border border-line bg-surface p-7 shadow-[var(--shadow-card)] sm:p-8">
          <div className="mb-5 flex items-start gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-amber-200 bg-warning-soft text-warning">
              <ShieldAlert className="h-5 w-5" />
            </div>
            <div>
              <h1 className="text-lg font-bold tracking-tight text-ink">
                Change temporary password
              </h1>
              <p className="mt-1 text-xs leading-relaxed text-ink-secondary">
                Welcome, <strong className="text-ink">{user.fullName || user.username}</strong>.
                You must replace your temporary password before accessing the dashboard.
              </p>
            </div>
          </div>

          {error && (
            <div className="mb-4">
              <Alert variant="error" title="Could not update password">
                {error}
              </Alert>
            </div>
          )}

          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            <Input
              label="Temporary Password"
              type="password"
              autoComplete="current-password"
              autoFocus
              value={currentPassword}
              onChange={(e) => {
                setCurrentPassword(e.target.value);
                if (fieldErrors.currentPassword) {
                  setFieldErrors((p) => ({ ...p, currentPassword: undefined }));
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
                  setFieldErrors((p) => ({ ...p, newPassword: undefined }));
                }
              }}
              error={fieldErrors.newPassword}
              hint="Minimum 8 characters. Must differ from temporary password."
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
                  setFieldErrors((p) => ({ ...p, confirmPassword: undefined }));
                }
              }}
              error={fieldErrors.confirmPassword}
              leftIcon={<KeyRound className="h-4 w-4" />}
              disabled={submitting}
            />

            <Button type="submit" variant="primary" size="lg" fullWidth isLoading={submitting}>
              {submitting ? 'Updating password…' : 'Set New Password'}
            </Button>
          </form>

          <div className="mt-5 border-t border-line pt-4 text-center">
            <button
              type="button"
              onClick={() => void handleSignOut()}
              className="inline-flex cursor-pointer items-center gap-1.5 text-xs font-semibold text-ink-secondary hover:text-danger"
            >
              <LogOut className="h-3.5 w-3.5" />
              Sign out instead
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
