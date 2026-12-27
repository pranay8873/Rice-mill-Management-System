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
  farmers: {
    base: `${env.apiPrefix}/farmers`,
    active: `${env.apiPrefix}/farmers/active`,
    search: `${env.apiPrefix}/farmers/search`,
    publicRegister: `${env.apiPrefix}/public/farmers/register`,
    byId: (id: number | string) => `${env.apiPrefix}/farmers/${id}`,
    deactivate: (id: number | string) => `${env.apiPrefix}/farmers/${id}/deactivate`,
    activate: (id: number | string) => `${env.apiPrefix}/farmers/${id}/activate`,
  },
  procurements: {
    base: `${env.apiPrefix}/procurements`,
    byId: (id: number | string) => `${env.apiPrefix}/procurements/${id}`,
    deactivate: (id: number | string) => `${env.apiPrefix}/procurements/${id}/deactivate`,
    byFarmer: (farmerId: number | string) => `${env.apiPrefix}/procurements/farmer/${farmerId}`,
    farmerSummary: (farmerId: number | string) =>
      `${env.apiPrefix}/procurements/farmer/${farmerId}/summary`,
    dateRange: `${env.apiPrefix}/procurements/date-range`,
    search: `${env.apiPrefix}/procurements/search`,
  },
  milling: {
    base: `${env.apiPrefix}/milling-batches`,
    byId: (id: number | string) => `${env.apiPrefix}/milling-batches/${id}`,
    deactivate: (id: number | string) => `${env.apiPrefix}/milling-batches/${id}/deactivate`,
    byFarmer: (farmerId: number | string) => `${env.apiPrefix}/milling-batches/farmer/${farmerId}`,
    farmerSummary: (farmerId: number | string) =>
      `${env.apiPrefix}/milling-batches/farmer/${farmerId}/summary`,
    byProcurement: (procurementId: number | string) =>
      `${env.apiPrefix}/milling-batches/procurement/${procurementId}`,
    dateRange: `${env.apiPrefix}/milling-batches/date-range`,
    search: `${env.apiPrefix}/milling-batches/search`,
    postToInventory: (id: number | string) =>
      `${env.apiPrefix}/inventory/milling-batches/${id}/post`,
  },
  inventoryItemsReadOnly: `${env.apiPrefix}/inventory/items`,
  farmerAuth: {
    requestOtp: `${env.apiPrefix}/auth/farmer/request-otp`,
    verifyOtp: `${env.apiPrefix}/auth/farmer/verify-otp`,
  },
  farmerPortal: {
    profile: `${env.apiPrefix}/farmer-portal/profile`,
    overview: `${env.apiPrefix}/farmer-portal/overview`,
    procurements: `${env.apiPrefix}/farmer-portal/procurements`,
    millingBatches: `${env.apiPrefix}/farmer-portal/milling-batches`,
    payments: `${env.apiPrefix}/farmer-portal/payments`,
  },
  users: {
    base: `${env.apiPrefix}/users`,
    byId: (id: number | string) => `${env.apiPrefix}/users/${id}`,
    deactivate: (id: number | string) => `${env.apiPrefix}/users/${id}/deactivate`,
    activate: (id: number | string) => `${env.apiPrefix}/users/${id}/activate`,
    resetPassword: (id: number | string) => `${env.apiPrefix}/users/${id}/reset-password`,
    role: (id: number | string) => `${env.apiPrefix}/users/${id}/role`,
  },
} as const;
