import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from 'react';
import {
  fetchCurrentUser,
  loginRequest,
  logoutRequest,
  refreshTokenRequest,
} from '../api/authApi';
import { verifyFarmerOtp } from '../api/farmerPortalApi';
import { registerSessionExpiredHandler } from '../api/client';
import { normalizeApiError } from '../lib/errors';
import { clearAccessToken, getAccessToken } from '../lib/tokenStore';
import {
  extractRoleNames,
  type LoginCredentials,
  type RoleName,
  type UserProfile,
} from '../types/auth';

type BootRestoreResult =
  | { status: 'authenticated'; profile: UserProfile }
  | { status: 'unauthenticated' }
  | { status: 'error'; message: string };

interface AuthContextValue {
  user: UserProfile | null;
  roles: RoleName[];
  isAuthenticated: boolean;
  isInitializing: boolean;
  initError: string | null;
  sessionExpiredNotice: boolean;
  clearSessionExpiredNotice: () => void;
  retryInitialization: () => void;
  dismissInitError: () => void;
  login: (credentials: LoginCredentials) => Promise<UserProfile>;
  loginWithFarmerOtp: (phoneNumber: string, otp: string) => Promise<UserProfile>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<UserProfile>;
  hasRole: (role: RoleName) => boolean;
  hasAnyRole: (allowed: RoleName[]) => boolean;
  invalidateLocalSession: (showExpiredNotice?: boolean) => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [isInitializing, setIsInitializing] = useState<boolean>(true);
  const [initError, setInitError] = useState<string | null>(null);
  const [initAttempt, setInitAttempt] = useState<number>(0);
  const [sessionExpiredNotice, setSessionExpiredNotice] = useState<boolean>(false);
  const bootPromiseRef = useRef<Promise<BootRestoreResult> | null>(null);

  const clearSessionExpiredNotice = useCallback(() => {
    setSessionExpiredNotice(false);
  }, []);

  const dismissInitError = useCallback(() => {
    setInitError(null);
  }, []);

  const retryInitialization = useCallback(() => {
    bootPromiseRef.current = null;
    setInitError(null);
    setIsInitializing(true);
    setInitAttempt((prev) => prev + 1);
  }, []);

  const invalidateLocalSession = useCallback((showExpiredNotice = false) => {
    clearAccessToken();
    setUser(null);
    if (showExpiredNotice) {
      setSessionExpiredNotice(true);
    }
  }, []);

  // Wire single-flight refresh failure in Axios interceptor to AuthContext state.
  useEffect(() => {
    registerSessionExpiredHandler(() => {
      invalidateLocalSession(true);
    });
    return () => {
      registerSessionExpiredHandler(null);
    };
  }, [invalidateLocalSession]);

  // Attempt silent session restore once on initial app boot (and on explicit retry)
  // using the HttpOnly refreshToken cookie. Sharing bootPromiseRef keeps React
  // StrictMode double-mounts from either dropping setIsInitializing(false) or
  // issuing duplicate POST /api/v1/auth/refresh calls.
  useEffect(() => {
    let isMounted = true;

    if (!bootPromiseRef.current) {
      bootPromiseRef.current = (async (): Promise<BootRestoreResult> => {
        try {
          if (!getAccessToken()) {
            await refreshTokenRequest();
          }
          const profile = await fetchCurrentUser();
          return { status: 'authenticated', profile };
        } catch (error) {
          clearAccessToken();
          const normalized = normalizeApiError(error);

          // HTTP 401 (including "Refresh token missing", expired, or revoked token)
          // is the normal unauthenticated state on startup — not an application error.
          if (normalized.isUnauthorized) {
            return { status: 'unauthenticated' };
          }

          // Network outages, timeouts, 5xx responses, or other unexpected non-401
          // failures surface a recoverable error state rather than an endless spinner.
          return { status: 'error', message: normalized.message };
        }
      })();
    }

    void bootPromiseRef.current.then((result) => {
      if (!isMounted) return;

      if (result.status === 'authenticated') {
        setUser(result.profile);
        setInitError(null);
        setSessionExpiredNotice(false);
      } else if (result.status === 'unauthenticated') {
        clearAccessToken();
        setUser(null);
        setInitError(null);
      } else {
        clearAccessToken();
        setUser(null);
        setInitError(result.message);
      }

      setIsInitializing(false);
    });

    return () => {
      isMounted = false;
    };
  }, [initAttempt]);

  const login = useCallback(async (credentials: LoginCredentials): Promise<UserProfile> => {
    setSessionExpiredNotice(false);
    setInitError(null);
    await loginRequest(credentials);
    const profile = await fetchCurrentUser();
    setUser(profile);
    return profile;
  }, []);

  const loginWithFarmerOtp = useCallback(
    async (phoneNumber: string, otp: string): Promise<UserProfile> => {
      setSessionExpiredNotice(false);
      setInitError(null);
      await verifyFarmerOtp(phoneNumber, otp);
      const profile = await fetchCurrentUser();
      setUser(profile);
      return profile;
    },
    [],
  );

  const logout = useCallback(async (): Promise<void> => {
    try {
      await logoutRequest();
    } finally {
      clearAccessToken();
      setUser(null);
      setSessionExpiredNotice(false);
    }
  }, []);

  const refreshProfile = useCallback(async (): Promise<UserProfile> => {
    const profile = await fetchCurrentUser();
    setUser(profile);
    return profile;
  }, []);

  const roles = useMemo(() => extractRoleNames(user), [user]);

  const hasRole = useCallback((role: RoleName) => roles.includes(role), [roles]);

  const hasAnyRole = useCallback(
    (allowed: RoleName[]) => {
      if (allowed.length === 0) return true;
      return roles.some((role) => allowed.includes(role));
    },
    [roles],
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      roles,
      isAuthenticated: Boolean(user && getAccessToken()),
      isInitializing,
      initError,
      sessionExpiredNotice,
      clearSessionExpiredNotice,
      retryInitialization,
      dismissInitError,
      login,
      loginWithFarmerOtp,
      logout,
      refreshProfile,
      hasRole,
      hasAnyRole,
      invalidateLocalSession,
    }),
    [
      user,
      roles,
      isInitializing,
      initError,
      sessionExpiredNotice,
      clearSessionExpiredNotice,
      retryInitialization,
      dismissInitError,
      login,
      loginWithFarmerOtp,
      logout,
      refreshProfile,
      hasRole,
      hasAnyRole,
      invalidateLocalSession,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider.');
  }
  return ctx;
}
