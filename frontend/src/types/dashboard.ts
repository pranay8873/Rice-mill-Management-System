/**
 * Exact DTO shapes from com.ricemill.management.dashboard.dto.*
 */

export interface DashboardDateParams {
  startDate?: string;
  endDate?: string;
}

export interface DashboardOverviewDTO {
  totalFarmers: number | null;
  activeFarmers: number | null;
  totalProcurements: number | null;
  totalProcurementQuantity: number | null;
  totalProcurementValue: number | null;
  totalCustomers: number | null;
  totalSales: number | null;
  totalSalesRevenue: number | null;
  totalInventoryItems: number | null;
  totalAvailableStock: number | null;
  totalMillingRecords: number | null;
  totalMillingQuantity: number | null;
}

export interface DashboardProcurementDTO {
  totalQuantity: number | null;
  totalAmount: number | null;
  totalPaidAmount: number | null;
  totalOutstanding: number | null;
  procurementCount: number | null;
  paddyVarietySummary: string | null;
}

export interface DashboardMillingDTO {
  totalOperations: number | null;
  totalPaddyProcessed: number | null;
  totalRiceOutput: number | null;
  totalByProductOutput: number | null;
  millingEfficiency: number | null;
  statusSummary: string | null;
}

export interface DashboardInventoryDTO {
  totalItems: number | null;
  availableStock: number | null;
  lowStockCount: number | null;
  outOfStockCount: number | null;
  packagingSummary: string | null;
  categorySummary: string | null;
}

export interface DashboardSalesDTO {
  totalSalesCount: number | null;
  totalSalesAmount: number | null;
  totalAmountReceived: number | null;
  totalOutstandingPayments: number | null;
  salesByDate: string | null;
  salesByCustomer: string | null;
  statusSummary: string | null;
}

export interface DashboardAccountingDTO {
  totalIncome: number | null;
  totalExpenses: number | null;
  netProfit: number | null;
  cashBalance: number | null;
  bankBalance: number | null;
  receivables: number | null;
  payables: number | null;
  postedEntryCount: number | null;
}

export interface DashboardRecentActivityDTO {
  activityId: string | null;
  description: string | null;
  activityType: string | null;
  activityDate: string | null;
  referenceCode: string | null;
}
