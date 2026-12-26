import type { ReactNode } from 'react';
import { Navigate } from 'react-router-dom';
import { FullPageLoader } from '../ui/Feedback';
import { useAuth } from '../../context/AuthContext';

export function PublicOnlyRoute({ children }: { children: ReactNode }) {
  const { isAuthenticated, isInitializing, hasRole } = useAuth();

  if (isInitializing) {
    return <FullPageLoader message="Checking session…" />;
  }

  if (isAuthenticated) {
    return <Navigate to={hasRole('FARMER') ? '/farmer/dashboard' : '/dashboard'} replace />;
  }

  return <>{children}</>;
}
