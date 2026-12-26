import type { ReactNode } from 'react';
import { AlertCircle, LogIn, RefreshCw } from 'lucide-react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { BrandLogo } from '../ui/BrandLogo';
import { Button } from '../ui/Button';
import { FullPageLoader } from '../ui/Feedback';
import { useAuth } from '../../context/AuthContext';
import type { RoleName } from '../../types/auth';

interface ProtectedRouteProps {
  allowedRoles?: RoleName[];
  children: ReactNode;
}

export function ProtectedRoute({ allowedRoles, children }: ProtectedRouteProps) {
  const {
    user,
    isAuthenticated,
    isInitializing,
    initError,
    retryInitialization,
    dismissInitError,
    hasAnyRole,
  } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  if (isInitializing) {
    return <FullPageLoader message="Verifying your session…" />;
  }

  if (initError && !isAuthenticated) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center bg-canvas px-4">
        <div className="w-full max-w-md rounded-2xl border border-line bg-surface p-7 text-center shadow-[var(--shadow-card)] sm:p-8">
          <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl border border-red-200 bg-danger-soft text-danger">
            <AlertCircle className="h-6 w-6" />
          </div>
          <div className="mt-4 flex items-center justify-center gap-2 text-xs font-semibold tracking-wider text-ink-muted uppercase">
            <BrandLogo className="h-5 w-5" variant="dark" />
            <span>RiceMill ERP</span>
          </div>
          <h1 className="mt-2 text-lg font-bold tracking-tight text-ink">
            Unable to verify session
          </h1>
          <p className="mt-2 text-sm leading-relaxed text-ink-secondary">{initError}</p>
          <div className="mt-6 flex flex-col gap-2.5 sm:flex-row sm:justify-center">
            <Button variant="primary" onClick={retryInitialization}>
              <RefreshCw className="h-4 w-4" />
              Retry
            </Button>
            <Button
              variant="outline"
              onClick={() => {
                dismissInitError();
                navigate('/login', { state: { from: location }, replace: true });
              }}
            >
              <LogIn className="h-4 w-4" />
              Go to Sign In
            </Button>
          </div>
        </div>
      </div>
    );
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (user?.mustChangePassword && location.pathname !== '/force-password-change') {
    return <Navigate to="/force-password-change" replace />;
  }

  if (allowedRoles && allowedRoles.length > 0 && !hasAnyRole(allowedRoles)) {
    if (user && !allowedRoles.includes('FARMER') && user.roles.some((r) => r.name === 'FARMER')) {
      return <Navigate to="/farmer/dashboard" replace />;
    }
    return <Navigate to="/unauthorized" replace />;
  }

  return <>{children}</>;
}
