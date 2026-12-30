import type { AccountType, AccountingTransactionType } from './accounting';
import type { MillingType, OwnershipType } from './milling';
import type { SalesOrderStatus, SalesPaymentStatus } from './sales';

/**
 * Exact TypeScript types mirroring backend Report controllers & DTOs.
 *
 * Numeric fields returned by the backend are typed as `number | null` so the UI
 * never silently substitutes `0` for missing/null values.
 */

export type ReportCategoryId =
  | 'procurement'
  | 'inventory'
  | 'milling'
  | 'sales'
  | 'accounting'
  | 'farmers';

export type DatePresetKey = 'all' | '7d' | '30d' | 'month' | 'quarter' | 'custom';

export interface ReportDateRange {
  startDate?: string; // yyyy-MM-dd
  endDate?: string; // yyyy-MM-dd
}

// ---------------------------------------------------------------------------
// Farmer Procurement Reports (FarmerProcurementReportController)
// ---------------------------------------------------------------------------

/** Mirrors com.ricemill.management.procurement.dto.report.FarmerProcurementReportDTO */
export interface FarmerProcurementReportDTO {
  farmerId: number | null;
  farmerName: string | null;
  procurementCount: number | null;
  totalNetWeight: number | null;
  totalAmount: number | null;
  totalPaidAmount: number | null;
  totalBalanceAmount: number | null;
  paymentStatus: string | null;
}

// ---------------------------------------------------------------------------
// Inventory Reports (InventoryReportController)
// ---------------------------------------------------------------------------

/** Mirrors com.ricemill.management.inventory.dto.report.InventorySummaryDTO */
export interface InventorySummaryReportDTO {
  totalItems: number | null;
  lowStockItemsCount: number | null;
  totalStockValue: number | null;
  totalMinimumStock: number | null;
  totalMaximumStock: number | null;
}

// ---------------------------------------------------------------------------
// Milling Reports (ReportsController)
// ---------------------------------------------------------------------------

/** Mirrors com.ricemill.management.milling.dto.report.MillingProductionSummaryDTO */
export interface MillingProductionSummaryDTO {
  totalInputPaddyWeight: number | null;
  totalHeadRiceWeight: number | null;
  totalBrokenRiceWeight: number | null;
  totalBranWeight: number | null;
  totalHuskWeight: number | null;
  totalOutputWeight: number | null;
  totalProcessingLossWeight: number | null;
  /**
   * Calculated by backend as: totalOutputWeight / totalInputPaddyWeight * 100
   * (includes head rice, broken rice, bran, and husk — not rice-only yield).
   */
  millingRecoveryPercentage: number | null;
  batchCount: number | null;
}

/** Mirrors com.ricemill.management.milling.dto.report.BatchWiseProductionDTO */
export interface BatchWiseProductionDTO {
  id: number;
  batchCode: string | null;
  millingDate: string | null; // yyyy-MM-dd
  paddyVariety: string | null;
  inputPaddyWeight: number | null;
  headRiceWeight: number | null;
  brokenRiceWeight: number | null;
  branWeight: number | null;
  huskWeight: number | null;
  totalOutputWeight: number | null;
  processingLossWeight: number | null;
  millingChargePerKg: number | null;
  totalMillingCharge: number | null;
  farmerName: string | null;
  ownershipType: string | null;
}

/** Mirrors com.ricemill.management.milling.dto.report.MillingBatchSummaryDTO */
export interface MillingBatchSummaryDTO {
  id: number;
  batchCode: string | null;
  millingDate: string | null;
  millingType: MillingType | null;
  ownershipType: OwnershipType | null;
  farmerName: string | null;
  paddyVariety: string | null;
  inputPaddyWeight: number | null;
  headRiceWeight: number | null;
  brokenRiceWeight: number | null;
  branWeight: number | null;
  huskWeight: number | null;
  totalOutputWeight: number | null;
  processingLossWeight: number | null;
  totalMillingCharge: number | null;
  paidAmount: number | null;
  balanceAmount: number | null;
  paymentStatus: string | null;
}

// ---------------------------------------------------------------------------
// Sales Reports (SalesReportController)
// ---------------------------------------------------------------------------

/** Mirrors com.ricemill.management.sales.dto.report.SalesSummaryDTO */
export interface SalesSummaryReportDTO {
  totalOrders: number | null;
  confirmedOrders: number | null;
  completedOrders: number | null;
  cancelledOrders: number | null;
  totalSalesAmount: number | null;
  totalPaidAmount: number | null;
  totalOutstandingAmount: number | null;
  partiallyPaidOrders: number | null;
}

/**
 * Mapped from List<Object[]> returned by GET /api/v1/reports/sales/outstanding:
 * [0: id, 1: orderNumber, 2: totalAmount, 3: paidAmount, 4: outstandingAmount, 5: paymentStatus]
 */
export interface SalesOutstandingRow {
  id: number;
  orderNumber: string | null;
  totalAmount: number | null;
  paidAmount: number | null;
  outstandingAmount: number | null;
  paymentStatus: SalesPaymentStatus | string | null;
}

/**
 * Mapped from List<Object[]> returned by GET /api/v1/reports/sales/payment-status:
 * [0: id, 1: orderNumber, 2: totalAmount, 3: paidAmount, 4: outstandingAmount, 5: paymentStatus, 6: orderStatus]
 */
export interface SalesPaymentStatusRow {
  id: number;
  orderNumber: string | null;
  totalAmount: number | null;
  paidAmount: number | null;
  outstandingAmount: number | null;
  paymentStatus: SalesPaymentStatus | string | null;
  orderStatus: SalesOrderStatus | string | null;
}

// ---------------------------------------------------------------------------
// Accounting Reports (AccountingReportController) — Provisional
// ---------------------------------------------------------------------------

/** Mirrors com.ricemill.management.accounting.dto.report.ProfitLossDTO */
export interface ProfitLossReportDTO {
  totalIncome: number | null;
  totalExpenses: number | null;
  netProfit: number | null;
  grossProfit: number | null;
  operatingIncome: number | null;
  operatingExpenses: number | null;
}

/**
 * Mapped from List<Object[]> returned by GET /api/v1/reports/accounting/trial-balance:
 * [0: accountCode, 1: accountName, 2: accountType, 3: signedBalance (totalDebit - totalCredit)]
 */
export interface TrialBalanceReportRow {
  accountCode: string | null;
  accountName: string | null;
  accountType: AccountType | string | null;
  signedBalance: number | null;
  /** Non-zero only when signedBalance > 0; null when signedBalance is missing. */
  debit: number | null;
  /** Non-zero only when signedBalance < 0; null when signedBalance is missing. */
  credit: number | null;
}

/**
 * Mapped from List<Object[]> returned by GET /api/v1/reports/accounting/account-balance:
 * [0: accountCode, 1: accountName, 2: accountType, 3: currentBalance]
 */
export interface AccountBalanceReportRow {
  accountCode: string | null;
  accountName: string | null;
  accountType: AccountType | string | null;
  currentBalance: number | null;
}

/**
 * Mapped from List<Object[]> returned by GET /api/v1/reports/accounting/journal-entry:
 * [0: journalNumber, 1: transactionDate, 2: description, 3: status, 4: reversedFlag, 5: referenceType, 6: referenceId]
 */
export interface JournalEntryReportRow {
  journalNumber: string | null;
  transactionDate: string | null;
  description: string | null;
  status: string | null;
  reversedFlag: string | null;
  referenceType: AccountingTransactionType | string | null;
  referenceId: number | null;
}

// ---------------------------------------------------------------------------
// Null-safe value helper & Date range helpers
// ---------------------------------------------------------------------------

/**
 * Converts an unknown JSON value to a finite number or null without ever
 * substituting 0 for null, undefined, or empty strings.
 */
export function toNullableNumber(value: unknown): number | null {
  if (value === null || value === undefined || value === '') return null;
  const num = Number(value);
  return Number.isFinite(num) ? num : null;
}

export function toNullableString(value: unknown): string | null {
  if (value === null || value === undefined) return null;
  const str = String(value).trim();
  return str.length > 0 ? str : null;
}

export function formatReportRangeLabel(range: ReportDateRange): string {
  if (range.startDate && range.endDate) {
    return `${range.startDate} to ${range.endDate}`;
  }
  if (range.startDate) return `From ${range.startDate}`;
  if (range.endDate) return `Up to ${range.endDate}`;
  return 'All Time';
}

export function computeDatePreset(preset: DatePresetKey): ReportDateRange {
  if (preset === 'all' || preset === 'custom') return {};
  const today = new Date();
  const fmt = (d: Date) => {
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  };
  const end = fmt(today);

  if (preset === '7d') {
    const start = new Date(today);
    start.setDate(today.getDate() - 6);
    return { startDate: fmt(start), endDate: end };
  }
  if (preset === '30d') {
    const start = new Date(today);
    start.setDate(today.getDate() - 29);
    return { startDate: fmt(start), endDate: end };
  }
  if (preset === 'month') {
    const start = new Date(today.getFullYear(), today.getMonth(), 1);
    return { startDate: fmt(start), endDate: end };
  }
  // quarter
  const qMonth = Math.floor(today.getMonth() / 3) * 3;
  const start = new Date(today.getFullYear(), qMonth, 1);
  return { startDate: fmt(start), endDate: end };
}
