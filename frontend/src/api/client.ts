import axios, {
  AxiosError,
  type AxiosInstance,
  type InternalAxiosRequestConfig,
} from 'axios';
import { API_ENDPOINTS, env } from '../config/env';
import { CSRF_HEADER_NAME, getCsrfTokenFromCookie } from '../lib/csrf';
import { clearAccessToken, getAccessToken, setAccessToken } from '../lib/tokenStore';
import type { ApiResponse } from '../types/api';

type SessionExpiredHandler = () => void;

let onSessionExpired: SessionExpiredHandler | null = null;
let inFlightRefresh: Promise<string> | null = null;

export function registerSessionExpiredHandler(handler: SessionExpiredHandler | null): void {
  onSessionExpired = handler;
}

/**
 * Bare Axios instance used for auth refresh/logout/CSRF priming so it never
 * enters the 401 refresh retry interceptor recursively.
 */
export const authHttpClient: AxiosInstance = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: env.apiTimeoutMs,
  withCredentials: true,
});

/**
 * Primary Axios instance for all authenticated API calls.
 * - Sends cookies (withCredentials: true) for refresh/CSRF support.
 * - Injects Bearer access token from in-memory tokenStore.
 * - Performs single-flight token refresh on 401 responses.
 */
export const apiClient: AxiosInstance = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: env.apiTimeoutMs,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
});

const AUTH_PATHS_NO_REFRESH = [
  API_ENDPOINTS.auth.login,
  API_ENDPOINTS.auth.refresh,
  API_ENDPOINTS.auth.logout,
  API_ENDPOINTS.farmerAuth.requestOtp,
  API_ENDPOINTS.farmerAuth.verifyOtp,
  API_ENDPOINTS.farmers.publicRegister,
  `${env.apiPrefix}/auth/bootstrap-admin`,
];

function shouldSkipRefresh(url?: string): boolean {
  if (!url) return false;
  return AUTH_PATHS_NO_REFRESH.some((path) => url.includes(path));
}

/**
 * Ensures the non-HttpOnly XSRF-TOKEN cookie is present before issuing
 * cookie-based CSRF-protected POST requests (/auth/refresh, /auth/logout).
 *
 * Calling /auth/refresh without X-XSRF-TOKEN is rejected by Spring's CsrfFilter
 * (403) before reaching AuthController, without touching the refreshToken cookie,
 * while causing CookieCsrfTokenRepository to emit a fresh XSRF-TOKEN cookie.
 */
export async function ensureCsrfToken(): Promise<string | null> {
  const existing = getCsrfTokenFromCookie();
  if (existing) {
    return existing;
  }

  try {
    await authHttpClient.post(API_ENDPOINTS.auth.refresh);
  } catch (error) {
    // 403 is expected from Spring's CsrfFilter when X-XSRF-TOKEN is absent,
    // which causes CookieCsrfTokenRepository to emit the XSRF-TOKEN cookie.
    // Rethrow 401 (e.g. "Refresh token missing"), network errors, and 5xx
    // so we do not mask failures or send redundant refresh requests.
    if (axios.isAxiosError(error) && error.response?.status === 403) {
      return getCsrfTokenFromCookie();
    }
    throw error;
  }

  return getCsrfTokenFromCookie();
}

/**
 * Executes POST /api/v1/auth/refresh with single-flight deduplication so
 * concurrent 401 responses share one refresh-token rotation request.
 */
export async function refreshAccessTokenSingleFlight(): Promise<string> {
  if (inFlightRefresh) {
    return inFlightRefresh;
  }

  inFlightRefresh = (async () => {
    const csrfToken = await ensureCsrfToken();
    const headers: Record<string, string> = {};
    if (csrfToken) {
      headers[CSRF_HEADER_NAME] = csrfToken;
    }

    const response = await authHttpClient.post<ApiResponse<string>>(
      API_ENDPOINTS.auth.refresh,
      undefined,
      { headers },
    );

    const newAccessToken = response.data?.data;
    if (!newAccessToken || typeof newAccessToken !== 'string') {
      throw new Error('Refresh response did not include a valid access token.');
    }

    setAccessToken(newAccessToken);
    return newAccessToken;
  })();

  try {
    return await inFlightRefresh;
  } finally {
    inFlightRefresh = null;
  }
}

apiClient.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = getAccessToken();
  if (token && !config.headers.Authorization) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

interface RetryableRequestConfig extends InternalAxiosRequestConfig {
  _retry?: boolean;
}

apiClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const originalRequest = error.config as RetryableRequestConfig | undefined;

    if (
      !originalRequest ||
      error.response?.status !== 401 ||
      originalRequest._retry ||
      shouldSkipRefresh(originalRequest.url)
    ) {
      return Promise.reject(error);
    }

    originalRequest._retry = true;

    try {
      const newToken = await refreshAccessTokenSingleFlight();
      originalRequest.headers.Authorization = `Bearer ${newToken}`;
      return apiClient(originalRequest);
    } catch (refreshError) {
      clearAccessToken();
      if (onSessionExpired) {
        onSessionExpired();
      }
      return Promise.reject(refreshError);
    }
  },
);
