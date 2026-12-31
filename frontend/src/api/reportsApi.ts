import { API_ENDPOINTS } from '../config/env';
import { toEndOfDayIso, toStartOfDayIso } from '../types/accounting';
import type { ApiResponse } from '../types/api';
import {
  toNullableNumber,
  toNullableString,
  type AccountBalanceReportRow,
  type BatchWiseProductionDTO,
  type FarmerProcurementReportDTO,
  type InventorySummaryReportDTO,
  type JournalEntryReportRow,
  type MillingBatchSummaryDTO,
  type MillingProductionSummaryDTO,
  type ProfitLossReportDTO,
  type ReportDateRange,
  type SalesOutstandingRow,
  type SalesPaymentStatusRow,
  type SalesSummaryReportDTO,
  type TrialBalanceReportRow,
} from '../types/reports';
import { apiClient } from './client';

/**
 * Dedicated Reports Module API client.
 *
 * Strictly integrates ONLY existing backend endpoints documented in:
 * - ReportsController (/api/v1/reports/milling/*)
 * - FarmerProcurementReportController (/api/v1/reports/farmer-procurement/*)
 * - InventoryReportController (/api/v1/reports/inventory/*)
 * - SalesReportController (/api/v1/reports/sales/*)
 * - AccountingReportController (/api/v1/reports/accounting/*)
 *
 * Design rule: Never substitute `0` for null/missing backend figures.
 * All numeric fields preserve `null` when the backend returns null or omits them.
 */

function buildLocalDateParams(range?: ReportDateRange): Record<string, string> | undefined {
  const params: Record<string, string> = {};
  if (range?.startDate?.trim()) params.startDate = range.startDate.trim();
  if (range?.endDate?.trim()) params.endDate = range.endDate.trim();
  return Object.keys(params).length > 0 ? params : undefined;
}

function buildLocalDateTimeParams(range?: ReportDateRange): Record<string, string> | undefined {
  const params: Record<string, string> = {};
  if (range?.startDate?.trim()) params.startDate = toStartOfDayIso(range.startDate.trim());
  if (range?.endDate?.trim()) params.endDate = toEndOfDayIso(range.endDate.trim());
  return Object.keys(params).length > 0 ? params : undefined;
}

// ---------------------------------------------------------------------------
// Milling Reports (ReportsController — accepts LocalDate yyyy-MM-dd)
// ---------------------------------------------------------------------------

/** GET /api/v1/reports/milling/production */
export async function getMillingProductionReport(
  range?: ReportDateRange,
  signal?: AbortSignal,
): Promise<MillingProductionSummaryDTO> {
  const res = await apiClient.get<ApiResponse<MillingProductionSummaryDTO>>(
    API_ENDPOINTS.reports.millingProduction,
    { params: buildLocalDateParams(range), signal },
  );
  const d = res.data?.data;
  if (!d) throw new Error('Milling production report response was empty.');
  return {
    totalInputPaddyWeight: toNullableNumber(d.totalInputPaddyWeight),
    totalHeadRiceWeight: toNullableNumber(d.totalHeadRiceWeight),
    totalBrokenRiceWeight: toNullableNumber(d.totalBrokenRiceWeight),
    totalBranWeight: toNullableNumber(d.totalBranWeight),
    totalHuskWeight: toNullableNumber(d.totalHuskWeight),
    totalOutputWeight: toNullableNumber(d.totalOutputWeight),
    totalProcessingLossWeight: toNullableNumber(d.totalProcessingLossWeight),
    millingRecoveryPercentage: toNullableNumber(d.millingRecoveryPercentage),
    batchCount: toNullableNumber(d.batchCount),
  };
}

/** GET /api/v1/reports/milling/batch-wise */
export async function getBatchWiseProductionReport(
  options?: { farmerId?: number | string; startDate?: string; endDate?: string },
  signal?: AbortSignal,
): Promise<BatchWiseProductionDTO[]> {
  const params: Record<string, string | number> = {};
  if (options?.farmerId !== undefined && options.farmerId !== '') {
    params.farmerId = options.farmerId;
  } else if (options?.startDate && options?.endDate) {
    params.startDate = options.startDate;
    params.endDate = options.endDate;
  }
  const res = await apiClient.get<ApiResponse<BatchWiseProductionDTO[]>>(
    API_ENDPOINTS.reports.millingBatchWise,
    { params: Object.keys(params).length > 0 ? params : undefined, signal },
  );
  return Array.isArray(res.data?.data) ? res.data.data : [];
}

/** GET /api/v1/reports/milling/summary/{batchId} */
export async function getMillingBatchSummaryReport(
  batchId: number | string,
  signal?: AbortSignal,
): Promise<MillingBatchSummaryDTO> {
  const res = await apiClient.get<ApiResponse<MillingBatchSummaryDTO>>(
    API_ENDPOINTS.reports.millingSummary(batchId),
    { signal },
  );
  if (!res.data?.data) throw new Error('Milling batch summary response was empty.');
  return res.data.data;
}

// ---------------------------------------------------------------------------
// Farmer Procurement Reports (FarmerProcurementReportController)
// ---------------------------------------------------------------------------

/** GET /api/v1/reports/farmer-procurement/summary/{farmerId} */
export async function getFarmerProcurementSummaryReport(
  farmerId: number | string,
  signal?: AbortSignal,
): Promise<FarmerProcurementReportDTO> {
  const res = await apiClient.get<ApiResponse<FarmerProcurementReportDTO>>(
    API_ENDPOINTS.reports.farmerProcurementSummary(farmerId),
    { signal },
  );
  const d = res.data?.data;
  if (!d) throw new Error('Farmer procurement summary response was empty.');
  return {
    farmerId: toNullableNumber(d.farmerId),
    farmerName: toNullableString(d.farmerName),
    procurementCount: toNullableNumber(d.procurementCount),
    totalNetWeight: toNullableNumber(d.totalNetWeight),
    totalAmount: toNullableNumber(d.totalAmount),
    totalPaidAmount: toNullableNumber(d.totalPaidAmount),
    totalBalanceAmount: toNullableNumber(d.totalBalanceAmount),
    paymentStatus: toNullableString(d.paymentStatus),
  };
}

/**
 * GET /api/v1/reports/farmer-procurement/by-date-range?startDate=...&endDate=...
 * Both startDate and endDate are required by the backend controller.
 * Returns one aggregated summary row per farmer for active lots in the range.
 */
export async function getFarmerProcurementsByDateRangeReport(
  startDate: string,
  endDate: string,
  signal?: AbortSignal,
): Promise<FarmerProcurementReportDTO[]> {
  const res = await apiClient.get<ApiResponse<FarmerProcurementReportDTO[]>>(
    API_ENDPOINTS.reports.farmerProcurementByDateRange,
    { params: { startDate, endDate }, signal },
  );
  const list = Array.isArray(res.data?.data) ? res.data.data : [];
  return list.map((d) => ({
    farmerId: toNullableNumber(d.farmerId),
    farmerName: toNullableString(d.farmerName),
    procurementCount: toNullableNumber(d.procurementCount),
    totalNetWeight: toNullableNumber(d.totalNetWeight),
    totalAmount: toNullableNumber(d.totalAmount),
    totalPaidAmount: toNullableNumber(d.totalPaidAmount),
    totalBalanceAmount: toNullableNumber(d.totalBalanceAmount),
    paymentStatus: toNullableString(d.paymentStatus),
  }));
}

// ---------------------------------------------------------------------------
// Inventory Reports (InventoryReportController)
// ---------------------------------------------------------------------------

/** GET /api/v1/reports/inventory/summary */
export async function getInventorySummaryReportNullSafe(
  signal?: AbortSignal,
): Promise<InventorySummaryReportDTO> {
  const res = await apiClient.get<ApiResponse<InventorySummaryReportDTO>>(
    API_ENDPOINTS.reports.inventorySummary,
    { signal },
  );
  const d = res.data?.data;
  if (!d) throw new Error('Inventory summary report response was empty.');
  return {
    totalItems: toNullableNumber(d.totalItems),
    lowStockItemsCount: toNullableNumber(d.lowStockItemsCount),
    totalStockValue: toNullableNumber(d.totalStockValue),
    totalMinimumStock: toNullableNumber(d.totalMinimumStock),
    totalMaximumStock: toNullableNumber(d.totalMaximumStock),
  };
}

// ---------------------------------------------------------------------------
// Sales Reports (SalesReportController)
// ---------------------------------------------------------------------------

/** GET /api/v1/reports/sales/summary */
export async function getSalesSummaryReportNullSafe(
  signal?: AbortSignal,
): Promise<SalesSummaryReportDTO> {
  const res = await apiClient.get<ApiResponse<SalesSummaryReportDTO>>(
    API_ENDPOINTS.reports.salesSummary,
    { signal },
  );
  const d = res.data?.data;
  if (!d) throw new Error('Sales summary report response was empty.');
  return {
    totalOrders: toNullableNumber(d.totalOrders),
    confirmedOrders: toNullableNumber(d.confirmedOrders),
    completedOrders: toNullableNumber(d.completedOrders),
    cancelledOrders: toNullableNumber(d.cancelledOrders),
    totalSalesAmount: toNullableNumber(d.totalSalesAmount),
    totalPaidAmount: toNullableNumber(d.totalPaidAmount),
    totalOutstandingAmount: toNullableNumber(d.totalOutstandingAmount),
    partiallyPaidOrders: toNullableNumber(d.partiallyPaidOrders),
  };
}

/** GET /api/v1/reports/sales/summary-by-date?startDate=...&endDate=... */
export async function getSalesSummaryByDateReportNullSafe(
  startDate: string,
  endDate: string,
  signal?: AbortSignal,
): Promise<SalesSummaryReportDTO> {
  const res = await apiClient.get<ApiResponse<SalesSummaryReportDTO>>(
    API_ENDPOINTS.reports.salesSummaryByDate,
    { params: { startDate, endDate }, signal },
  );
  const d = res.data?.data;
  if (!d) throw new Error('Sales summary by date response was empty.');
  return {
    totalOrders: toNullableNumber(d.totalOrders),
    confirmedOrders: toNullableNumber(d.confirmedOrders),
    completedOrders: toNullableNumber(d.completedOrders),
    cancelledOrders: toNullableNumber(d.cancelledOrders),
    totalSalesAmount: toNullableNumber(d.totalSalesAmount),
    totalPaidAmount: toNullableNumber(d.totalPaidAmount),
    totalOutstandingAmount: toNullableNumber(d.totalOutstandingAmount),
    partiallyPaidOrders: toNullableNumber(d.partiallyPaidOrders),
  };
}

/**
 * GET /api/v1/reports/sales/outstanding
 * Tuple order: [id, orderNumber, totalAmount, paidAmount, outstandingAmount, paymentStatus]
 */
export async function getSalesOutstandingReport(
  signal?: AbortSignal,
): Promise<SalesOutstandingRow[]> {
  const res = await apiClient.get<ApiResponse<unknown[][]>>(
    API_ENDPOINTS.reports.salesOutstanding,
    { signal },
  );
  const raw = Array.isArray(res.data?.data) ? res.data.data : [];
  return raw.map((row) => ({
    id: Number(row[0]),
    orderNumber: toNullableString(row[1]),
    totalAmount: toNullableNumber(row[2]),
    paidAmount: toNullableNumber(row[3]),
    outstandingAmount: toNullableNumber(row[4]),
    paymentStatus: toNullableString(row[5]),
  }));
}

/**
 * GET /api/v1/reports/sales/payment-status
 * Tuple order: [id, orderNumber, totalAmount, paidAmount, outstandingAmount, paymentStatus, orderStatus]
 */
export async function getSalesPaymentStatusReport(
  signal?: AbortSignal,
): Promise<SalesPaymentStatusRow[]> {
  const res = await apiClient.get<ApiResponse<unknown[][]>>(
    API_ENDPOINTS.reports.salesPaymentStatus,
    { signal },
  );
  const raw = Array.isArray(res.data?.data) ? res.data.data : [];
  return raw.map((row) => ({
    id: Number(row[0]),
    orderNumber: toNullableString(row[1]),
    totalAmount: toNullableNumber(row[2]),
    paidAmount: toNullableNumber(row[3]),
    outstandingAmount: toNullableNumber(row[4]),
    paymentStatus: toNullableString(row[5]),
    orderStatus: toNullableString(row[6]),
  }));
}

// ---------------------------------------------------------------------------
// Accounting Reports (AccountingReportController — accepts LocalDateTime ISO)
// All values preserved as null when missing; provisional pending audit.
// ---------------------------------------------------------------------------

/** GET /api/v1/reports/accounting/profit-loss */
export async function getProfitLossReportNullSafe(
  range?: ReportDateRange,
  signal?: AbortSignal,
): Promise<ProfitLossReportDTO> {
  const res = await apiClient.get<ApiResponse<ProfitLossReportDTO>>(
    API_ENDPOINTS.reports.accountingProfitLoss,
    { params: buildLocalDateTimeParams(range), signal },
  );
  const d = res.data?.data;
  if (!d) throw new Error('Profit & Loss report response was empty.');
  return {
    totalIncome: toNullableNumber(d.totalIncome),
    totalExpenses: toNullableNumber(d.totalExpenses),
    netProfit: toNullableNumber(d.netProfit),
    grossProfit: toNullableNumber(d.grossProfit),
    operatingIncome: toNullableNumber(d.operatingIncome),
    operatingExpenses: toNullableNumber(d.operatingExpenses),
  };
}

/** GET /api/v1/reports/accounting/cash-flow */
export async function getCashFlowReportNullSafe(
  range?: ReportDateRange,
  signal?: AbortSignal,
): Promise<number | null> {
  const res = await apiClient.get<ApiResponse<number | null>>(
    API_ENDPOINTS.reports.accountingCashFlow,
    { params: buildLocalDateTimeParams(range), signal },
  );
  return toNullableNumber(res.data?.data);
}

/**
 * GET /api/v1/reports/accounting/trial-balance
 * Tuple order: [accountCode, accountName, accountType, signedBalance]
 */
export async function getTrialBalanceReportNullSafe(
  range?: ReportDateRange,
  signal?: AbortSignal,
): Promise<TrialBalanceReportRow[]> {
  const res = await apiClient.get<ApiResponse<unknown[][]>>(
    API_ENDPOINTS.reports.accountingTrialBalance,
    { params: buildLocalDateTimeParams(range), signal },
  );
  const raw = Array.isArray(res.data?.data) ? res.data.data : [];
  return raw.map((row) => {
    const signedBalance = toNullableNumber(row[3]);
    return {
      accountCode: toNullableString(row[0]),
      accountName: toNullableString(row[1]),
      accountType: toNullableString(row[2]),
      signedBalance,
      debit: signedBalance === null ? null : signedBalance > 0 ? signedBalance : 0,
      credit: signedBalance === null ? null : signedBalance < 0 ? Math.abs(signedBalance) : 0,
    };
  });
}

/**
 * GET /api/v1/reports/accounting/account-balance
 * Tuple order: [accountCode, accountName, accountType, currentBalance]
 */
export async function getAccountBalanceReportNullSafe(
  signal?: AbortSignal,
): Promise<AccountBalanceReportRow[]> {
  const res = await apiClient.get<ApiResponse<unknown[][]>>(
    API_ENDPOINTS.reports.accountingAccountBalance,
    { signal },
  );
  const raw = Array.isArray(res.data?.data) ? res.data.data : [];
  return raw.map((row) => ({
    accountCode: toNullableString(row[0]),
    accountName: toNullableString(row[1]),
    accountType: toNullableString(row[2]),
    currentBalance: toNullableNumber(row[3]),
  }));
}

/**
 * GET /api/v1/reports/accounting/journal-entry
 * Tuple order: [journalNumber, transactionDate, description, status, reversedFlag, referenceType, referenceId]
 */
export async function getJournalEntryReportNullSafe(
  range?: ReportDateRange,
  signal?: AbortSignal,
): Promise<JournalEntryReportRow[]> {
  const res = await apiClient.get<ApiResponse<unknown[][]>>(
    API_ENDPOINTS.reports.accountingJournalEntry,
    { params: buildLocalDateTimeParams(range), signal },
  );
  const raw = Array.isArray(res.data?.data) ? res.data.data : [];
  return raw.map((row) => ({
    journalNumber: toNullableString(row[0]),
    transactionDate: toNullableString(row[1]),
    description: toNullableString(row[2]),
    status: toNullableString(row[3]),
    reversedFlag: toNullableString(row[4]),
    referenceType: toNullableString(row[5]),
    referenceId: toNullableNumber(row[6]),
  }));
}

/** GET /api/v1/reports/accounting/receivables */
export async function getAccountsReceivableReportNullSafe(
  signal?: AbortSignal,
): Promise<number | null> {
  const res = await apiClient.get<ApiResponse<number | null>>(
    API_ENDPOINTS.reports.accountingReceivables,
    { signal },
  );
  return toNullableNumber(res.data?.data);
}

/** GET /api/v1/reports/accounting/payables */
export async function getAccountsPayableReportNullSafe(
  signal?: AbortSignal,
): Promise<number | null> {
  const res = await apiClient.get<ApiResponse<number | null>>(
    API_ENDPOINTS.reports.accountingPayables,
    { signal },
  );
  return toNullableNumber(res.data?.data);
}
