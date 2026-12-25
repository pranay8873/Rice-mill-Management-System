const rawBaseUrl = (import.meta.env.VITE_API_BASE_URL ?? '').trim();

/**
 * Centralized API configuration.
 * - In local development, leaving VITE_API_BASE_URL empty routes requests through
 *   the Vite dev proxy (/api -> http://localhost:8080) so cookies stay same-origin.
 * - In production, set VITE_API_BASE_URL to the backend origin (e.g. https://api.example.com).
 */
export const env = {
  apiBaseUrl: rawBaseUrl.replace(/\/+$/, ''),
  apiPrefix: '/api/v1',
  apiTimeoutMs: Number(import.meta.env.VITE_API_TIMEOUT_MS) || 15_000,
} as const;

export const API_ENDPOINTS = {
  auth: {
    login: `${env.apiPrefix}/auth/login`,
    refresh: `${env.apiPrefix}/auth/refresh`,
    logout: `${env.apiPrefix}/auth/logout`,
    me: `${env.apiPrefix}/auth/me`,
    changePassword: `${env.apiPrefix}/auth/change-password`,
  },
  dashboard: {
    overview: `${env.apiPrefix}/dashboard/overview`,
    procurement: `${env.apiPrefix}/dashboard/procurement`,
    milling: `${env.apiPrefix}/dashboard/milling`,
    inventory: `${env.apiPrefix}/dashboard/inventory`,
    sales: `${env.apiPrefix}/dashboard/sales`,
    accounting: `${env.apiPrefix}/dashboard/accounting`,
    recentActivities: `${env.apiPrefix}/dashboard/recent-activities`,
  },
} as const;
