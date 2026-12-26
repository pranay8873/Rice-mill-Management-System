import { useEffect, useState, type FormEvent } from 'react';
import {
  ArrowRight,
  Clock,
  Eye,
  EyeOff,
  Lock,
  ShieldCheck,
  User,
} from 'lucide-react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Alert } from '../components/ui/Alert';
import { BrandLogo } from '../components/ui/BrandLogo';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';
import { normalizeApiError } from '../lib/errors';
import { formatDuration } from '../lib/format';

interface LocationState {
  from?: { pathname?: string };
  username?: string;
}

export default function LoginPage() {
  const { login, sessionExpiredNotice, clearSessionExpiredNotice } = useAuth();
  const { showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();
  const locationState = location.state as LocationState | null;
  const redirectTarget = locationState?.from?.pathname || '/dashboard';

  const [username, setUsername] = useState(locationState?.username ?? '');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<{ username?: string; password?: string }>({});
  const [lockoutSeconds, setLockoutSeconds] = useState<number>(0);

  // Live countdown when backend returns 429 lockout
  useEffect(() => {
    if (lockoutSeconds <= 0) return;
    const timer = window.setInterval(() => {
      setLockoutSeconds((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);
    return () => window.clearInterval(timer);
  }, [lockoutSeconds]);

  function validateForm(): boolean {
    const nextErrors: { username?: string; password?: string } = {};
    if (!username.trim()) {
      nextErrors.username = 'Enter your username.';
    }
    if (!password) {
      nextErrors.password = 'Enter your password.';
    }
    setFieldErrors(nextErrors);
    return Object.keys(nextErrors).length === 0;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (submitting || lockoutSeconds > 0) return;

    setErrorMessage(null);
    clearSessionExpiredNotice();

    if (!validateForm()) return;

    setSubmitting(true);
    try {
      const profile = await login({ username: username.trim(), password });
      showToast({
        title: `Welcome back, ${profile.fullName?.trim() || profile.username}`,
        description: 'You are now signed in to RiceMill ERP.',
        variant: 'success',
      });
      navigate(redirectTarget === '/login' ? '/dashboard' : redirectTarget, { replace: true });
    } catch (err) {
      const normalized = normalizeApiError(err);
      if (normalized.isRateLimited) {
        const waitSeconds = normalized.retryAfterSeconds ?? 900;
        setLockoutSeconds(waitSeconds);
        setErrorMessage(normalized.message);
      } else {
        setErrorMessage(normalized.message);
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="flex min-h-screen bg-canvas">
      {/* Left Brand / Editorial Panel (Desktop) */}
      <aside className="relative hidden w-[46%] max-w-[580px] flex-col justify-between overflow-hidden bg-sidebar p-10 text-white lg:flex xl:p-14">
        {/* Subtle geometric grain-field background pattern */}
        <div
          className="pointer-events-none absolute inset-0 opacity-[0.07]"
          style={{
            backgroundImage:
              'radial-gradient(circle at 20% 25%, #cf9238 0, transparent 42%), radial-gradient(circle at 85% 75%, #248063 0, transparent 45%)',
          }}
          aria-hidden="true"
        />
        <div
          className="pointer-events-none absolute inset-0 opacity-[0.04]"
          style={{
            backgroundImage:
              'linear-gradient(to right, #ffffff 1px, transparent 1px), linear-gradient(to bottom, #ffffff 1px, transparent 1px)',
            backgroundSize: '48px 48px',
          }}
          aria-hidden="true"
        />

        {/* Brand mark */}
        <div className="relative z-10 flex items-center gap-3">
          <BrandLogo className="h-10 w-10 shadow-sm" variant="light" />
          <div>
            <p className="text-base font-bold tracking-tight text-white">RiceMill ERP</p>
            <p className="text-[11px] font-medium tracking-wider text-emerald-200/70 uppercase">
              Mill Management System
            </p>
          </div>
        </div>

        {/* Center message */}
        <div className="relative z-10 max-w-md space-y-6">
          <div className="inline-flex items-center gap-2 rounded-full border border-white/10 bg-white/[0.05] px-3 py-1 text-[11px] font-semibold tracking-wide text-grain-light">
            <span className="h-1.5 w-1.5 rounded-full bg-grain-light" />
            Unified Agro-Industrial Operations
          </div>

          <h1 className="text-3xl font-bold leading-[1.18] tracking-tight text-white xl:text-[34px]">
            Precision control from paddy procurement to final dispatch.
          </h1>

          <p className="text-sm leading-relaxed text-emerald-50/72">
            Monitor farmer procurement, direct and custom milling batches, stock levels, sales
            orders, and financial ledgers from one role-secured workspace.
          </p>

          <div className="grid grid-cols-2 gap-3 pt-2">
            {[
              { title: 'Role-Secured Access', desc: 'Admin, Manager, Accountant & Operator' },
              { title: 'Real-Time Operations', desc: 'Connected directly to Spring Boot API v1' },
            ].map((item) => (
              <div
                key={item.title}
                className="rounded-xl border border-white/10 bg-white/[0.04] p-3.5"
              >
                <p className="text-xs font-semibold text-white">{item.title}</p>
                <p className="mt-1 text-[11px] leading-snug text-emerald-100/60">{item.desc}</p>
              </div>
            ))}
          </div>
        </div>

        {/* Footer security note */}
        <div className="relative z-10 flex items-center gap-2.5 text-xs text-emerald-100/60">
          <ShieldCheck className="h-4 w-4 shrink-0 text-grain-light" />
          <span>Protected by in-memory JWT sessions, HttpOnly refresh cookies &amp; CSRF guards.</span>
        </div>
      </aside>

      {/* Right Sign-In Form Panel */}
      <main className="flex flex-1 flex-col items-center justify-center px-5 py-10 sm:px-8">
        <div className="animate-fade-in-up w-full max-w-[420px]">
          {/* Mobile brand header */}
          <div className="mb-8 flex items-center gap-3 lg:hidden">
            <BrandLogo className="h-9.5 w-9.5" variant="dark" />
            <div>
              <p className="text-base font-bold tracking-tight text-ink">RiceMill ERP</p>
              <p className="text-[11px] font-medium tracking-wider text-ink-muted uppercase">
                Mill Management System
              </p>
            </div>
          </div>

          <div className="rounded-2xl border border-line bg-surface p-7 shadow-[var(--shadow-card)] sm:p-8">
            <div className="mb-6">
              <h2 className="text-xl font-bold tracking-tight text-ink">Sign in to your account</h2>
              <p className="mt-1.5 text-sm text-ink-secondary">
                Enter your mill credentials to access the management workspace.
              </p>
            </div>

            <div className="space-y-4">
              {sessionExpiredNotice && !errorMessage && (
                <Alert variant="warning" title="Session expired">
                  Your session has ended for security. Please sign in again to continue.
                </Alert>
              )}

              {lockoutSeconds > 0 ? (
                <Alert variant="warning" title="Account temporarily locked">
                  <p>{errorMessage || 'Too many failed login attempts.'}</p>
                  <p className="mt-1.5 inline-flex items-center gap-1.5 font-mono text-xs font-semibold">
                    <Clock className="h-3.5 w-3.5" />
                    Retry available in {formatDuration(lockoutSeconds)}
                  </p>
                </Alert>
              ) : (
                errorMessage && (
                  <Alert variant="error" title="Sign-in failed">
                    {errorMessage}
                  </Alert>
                )
              )}

              <form onSubmit={handleSubmit} noValidate className="space-y-4">
                <Input
                  label="Username"
                  name="username"
                  type="text"
                  autoComplete="username"
                  autoFocus
                  placeholder="Enter your username"
                  value={username}
                  onChange={(event) => {
                    setUsername(event.target.value);
                    if (fieldErrors.username) {
                      setFieldErrors((prev) => ({ ...prev, username: undefined }));
                    }
                  }}
                  error={fieldErrors.username}
                  leftIcon={<User className="h-4 w-4" />}
                  disabled={submitting}
                />

                <Input
                  label="Password"
                  name="password"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  placeholder="Enter your password"
                  value={password}
                  onChange={(event) => {
                    setPassword(event.target.value);
                    if (fieldErrors.password) {
                      setFieldErrors((prev) => ({ ...prev, password: undefined }));
                    }
                  }}
                  error={fieldErrors.password}
                  leftIcon={<Lock className="h-4 w-4" />}
                  rightElement={
                    <button
                      type="button"
                      onClick={() => setShowPassword((prev) => !prev)}
                      className="flex h-7 w-7 cursor-pointer items-center justify-center rounded-md text-ink-muted transition-colors hover:bg-canvas hover:text-ink"
                      aria-label={showPassword ? 'Hide password' : 'Show password'}
                    >
                      {showPassword ? (
                        <EyeOff className="h-4 w-4" />
                      ) : (
                        <Eye className="h-4 w-4" />
                      )}
                    </button>
                  }
                  disabled={submitting}
                />

                <div className="pt-1.5">
                  <Button
                    type="submit"
                    variant="primary"
                    size="lg"
                    fullWidth
                    isLoading={submitting}
                    disabled={lockoutSeconds > 0}
                  >
                    {submitting ? 'Signing in…' : 'Sign in'}
                    {!submitting && <ArrowRight className="h-4 w-4" />}
                  </Button>
                </div>
              </form>

              <div className="border-t border-line pt-4 text-center space-y-1.5">
                <p className="text-xs text-ink-secondary">
                  Registered farmer?{' '}
                  <Link
                    to="/farmer/login"
                    className="font-semibold text-brand hover:underline"
                  >
                    Farmer OTP Login
                  </Link>
                  {' · '}
                  <Link
                    to="/farmer-registration"
                    className="font-semibold text-brand hover:underline"
                  >
                    Register as a Farmer
                  </Link>
                </p>
              </div>
            </div>
          </div>

          <p className="mt-6 text-center text-xs leading-relaxed text-ink-muted">
            Accounts are provisioned by your system administrator. After 5 failed attempts, login is
            locked for 15 minutes.
          </p>
        </div>
      </main>
    </div>
  );
}
