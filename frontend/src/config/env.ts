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
  inventory: {
    items: `${env.apiPrefix}/inventory/items`,
    byId: (id: number | string) => `${env.apiPrefix}/inventory/items/${id}`,
    deactivate: (id: number | string) => `${env.apiPrefix}/inventory/items/${id}/deactivate`,
    stockIn: (id: number | string) => `${env.apiPrefix}/inventory/items/${id}/stock-in`,
    stockOut: (id: number | string) => `${env.apiPrefix}/inventory/items/${id}/stock-out`,
    adjust: (id: number | string) => `${env.apiPrefix}/inventory/items/${id}/adjust`,
    stock: (id: number | string) => `${env.apiPrefix}/inventory/items/${id}/stock`,
    lowStock: `${env.apiPrefix}/inventory/items/low-stock`,
    search: `${env.apiPrefix}/inventory/items/search`,
    byCategory: (category: string) => `${env.apiPrefix}/inventory/items/category/${category}`,
    transactions: (id: number | string) => `${env.apiPrefix}/inventory/items/${id}/transactions`,
  },
  reports: {
    millingSummary: (batchId: number | string) =>
      `${env.apiPrefix}/reports/milling/summary/${batchId}`,
    millingProduction: `${env.apiPrefix}/reports/milling/production`,
    millingBatchWise: `${env.apiPrefix}/reports/milling/batch-wise`,
    farmerProcurementSummary: (farmerId: number | string) =>
      `${env.apiPrefix}/reports/farmer-procurement/summary/${farmerId}`,
    farmerProcurementByDateRange: `${env.apiPrefix}/reports/farmer-procurement/by-date-range`,
    inventorySummary: `${env.apiPrefix}/reports/inventory/summary`,
    inventoryLowStock: `${env.apiPrefix}/reports/inventory/low-stock`,
    salesSummary: `${env.apiPrefix}/reports/sales/summary`,
    salesSummaryByDate: `${env.apiPrefix}/reports/sales/summary-by-date`,
    salesOutstanding: `${env.apiPrefix}/reports/sales/outstanding`,
    salesPaymentStatus: `${env.apiPrefix}/reports/sales/payment-status`,
    accountingProfitLoss: `${env.apiPrefix}/reports/accounting/profit-loss`,
    accountingCashFlow: `${env.apiPrefix}/reports/accounting/cash-flow`,
    accountingTrialBalance: `${env.apiPrefix}/reports/accounting/trial-balance`,
    accountingAccountBalance: `${env.apiPrefix}/reports/accounting/account-balance`,
    accountingJournalEntry: `${env.apiPrefix}/reports/accounting/journal-entry`,
    accountingReceivables: `${env.apiPrefix}/reports/accounting/receivables`,
    accountingPayables: `${env.apiPrefix}/reports/accounting/payables`,
  },
  accounting: {
    accounts: {
      base: `${env.apiPrefix}/accounting/accounts`,
      byId: (id: number | string) => `${env.apiPrefix}/accounting/accounts/${id}`,
      deactivate: (id: number | string) => `${env.apiPrefix}/accounting/accounts/${id}/deactivate`,
      balance: (id: number | string) => `${env.apiPrefix}/accounting/accounts/${id}/balance`,
      byType: (type: string) => `${env.apiPrefix}/accounting/accounts/type/${type}`,
      search: `${env.apiPrefix}/accounting/accounts/search`,
    },
    expenses: {
      base: `${env.apiPrefix}/accounting/expenses`,
      byId: (id: number | string) => `${env.apiPrefix}/accounting/expenses/${id}`,
      post: (id: number | string) => `${env.apiPrefix}/accounting/expenses/${id}/post`,
      byCategory: (category: string) => `${env.apiPrefix}/accounting/expenses/category/${category}`,
      dateRange: `${env.apiPrefix}/accounting/expenses/date-range`,
      search: `${env.apiPrefix}/accounting/expenses/search`,
    },
    transactions: {
      base: `${env.apiPrefix}/accounting/transactions`,
      byId: (id: number | string) => `${env.apiPrefix}/accounting/transactions/${id}`,
      income: `${env.apiPrefix}/accounting/transactions/income`,
      expense: `${env.apiPrefix}/accounting/transactions/expense`,
      transfer: `${env.apiPrefix}/accounting/transactions/transfer`,
      byType: (type: string) => `${env.apiPrefix}/accounting/transactions/type/${type}`,
      byAccount: (accountId: number | string) =>
        `${env.apiPrefix}/accounting/transactions/account/${accountId}`,
      dateRange: `${env.apiPrefix}/accounting/transactions/date-range`,
      byPaymentMethod: (method: string) =>
        `${env.apiPrefix}/accounting/transactions/payment-method/${method}`,
      search: `${env.apiPrefix}/accounting/transactions/search`,
    },
    journalEntries: {
      base: `${env.apiPrefix}/accounting/journal-entries`,
      byId: (id: number | string) => `${env.apiPrefix}/accounting/journal-entries/${id}`,
      post: (id: number | string) => `${env.apiPrefix}/accounting/journal-entries/${id}/post`,
      reverse: (id: number | string) => `${env.apiPrefix}/accounting/journal-entries/${id}/reverse`,
      posted: `${env.apiPrefix}/accounting/journal-entries/posted`,
      draft: `${env.apiPrefix}/accounting/journal-entries/draft`,
      search: `${env.apiPrefix}/accounting/journal-entries/search`,
      balanced: (id: number | string) => `${env.apiPrefix}/accounting/journal-entries/${id}/balanced`,
      lines: (id: number | string) => `${env.apiPrefix}/accounting/journal-entries/${id}/lines`,
    },
  },
  sales: {
    orders: `${env.apiPrefix}/sales/orders`,
    byId: (id: number | string) => `${env.apiPrefix}/sales/orders/${id}`,
    byNumber: (orderNumber: string) =>
      `${env.apiPrefix}/sales/orders/number/${encodeURIComponent(orderNumber)}`,
    confirm: (id: number | string) => `${env.apiPrefix}/sales/orders/${id}/confirm`,
    complete: (id: number | string) => `${env.apiPrefix}/sales/orders/${id}/complete`,
    cancel: (id: number | string) => `${env.apiPrefix}/sales/orders/${id}/cancel`,
    payments: (id: number | string) => `${env.apiPrefix}/sales/orders/${id}/payments`,
    byCustomer: (customerId: number | string) =>
      `${env.apiPrefix}/sales/orders/customer/${customerId}`,
    byStatus: (status: string) => `${env.apiPrefix}/sales/orders/status/${status}`,
    byPaymentStatus: (status: string) => `${env.apiPrefix}/sales/orders/payment-status/${status}`,
    dateRange: `${env.apiPrefix}/sales/orders/date-range`,
    search: `${env.apiPrefix}/sales/orders/search`,
    summary: (id: number | string) => `${env.apiPrefix}/sales/orders/${id}/summary`,
  },
  customers: {
    base: `${env.apiPrefix}/customers`,
    byId: (id: number | string) => `${env.apiPrefix}/customers/${id}`,
    byCode: (code: string) => `${env.apiPrefix}/customers/code/${encodeURIComponent(code)}`,
    deactivate: (id: number | string) => `${env.apiPrefix}/customers/${id}/deactivate`,
    search: `${env.apiPrefix}/customers/search`,
    searchPhone: `${env.apiPrefix}/customers/search/phone`,
    byType: (customerType: string) => `${env.apiPrefix}/customers/type/${customerType}`,
    byCity: (city: string) => `${env.apiPrefix}/customers/city/${encodeURIComponent(city)}`,
    account: (id: number | string) => `${env.apiPrefix}/customers/${id}/account`,
  },
  salesOrdersByCustomer: (customerId: number | string) =>
    `${env.apiPrefix}/sales/orders/customer/${customerId}`,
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
