import type { CustomerType } from './customer';
import type { InventoryItem } from './inventory';

/**
 * Exact TypeScript types mirroring backend Sales DTOs & enums:
 * - com.ricemill.management.sales.enums.SalesOrderStatus
 * - com.ricemill.management.sales.enums.PaymentStatus
 * - com.ricemill.management.sales.dto.request.SalesOrderRequestDTO
 * - com.ricemill.management.sales.dto.request.SalesOrderItemRequestDTO
 * - com.ricemill.management.sales.dto.request.SalesOrderUpdateDTO
 * - com.ricemill.management.sales.dto.request.SalesPaymentRequestDTO
 * - com.ricemill.management.sales.dto.response.SalesOrderResponseDTO
 * - com.ricemill.management.sales.dto.response.SalesOrderItemResponseDTO
 * - com.ricemill.management.sales.dto.response.SalesOrderSummaryDTO
 * - com.ricemill.management.sales.dto.report.SalesSummaryDTO
 */

export type SalesOrderStatus = 'DRAFT' | 'CONFIRMED' | 'PROCESSING' | 'COMPLETED' | 'CANCELLED';
export type SalesPaymentStatus = 'UNPAID' | 'PARTIALLY_PAID' | 'PAID';

export const SALES_ORDER_STATUSES: SalesOrderStatus[] = [
  'DRAFT',
  'CONFIRMED',
  'PROCESSING',
  'COMPLETED',
  'CANCELLED',
];

export const SALES_ORDER_STATUS_LABELS: Record<SalesOrderStatus, string> = {
  DRAFT: 'Draft',
  CONFIRMED: 'Confirmed',
  PROCESSING: 'Processing',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
};

export const SALES_PAYMENT_STATUSES: SalesPaymentStatus[] = [
  'UNPAID',
  'PARTIALLY_PAID',
  'PAID',
];

export const SALES_PAYMENT_STATUS_LABELS: Record<SalesPaymentStatus, string> = {
  UNPAID: 'Unpaid',
  PARTIALLY_PAID: 'Partially Paid',
  PAID: 'Paid',
};

export interface SalesOrderItem {
  id: number;
  inventoryItemId: number;
  inventoryItemName: string;
  itemCode: string;
  quantity: number;
  unitPrice: number;
  discountAmount: number;
  taxAmount: number;
  lineTotal: number;
  createdAt: string;
  updatedAt: string;
}

export interface SalesOrder {
  id: number;
  orderNumber: string;
  customerId: number;
  customerName: string;
  customerType: CustomerType;
  orderDate: string; // yyyy-MM-dd
  deliveryDate: string | null; // yyyy-MM-dd
  orderStatus: SalesOrderStatus;
  paymentStatus: SalesPaymentStatus;
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  totalAmount: number;
  paidAmount: number;
  outstandingAmount: number;
  stockDeducted: boolean;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
  items: SalesOrderItem[];
}

export interface SalesOrderSummary {
  id: number;
  orderNumber: string;
  orderDate: string;
  orderStatus: SalesOrderStatus;
  paymentStatus: SalesPaymentStatus;
  totalAmount: number;
  paidAmount: number;
  outstandingAmount: number;
  availableCredit: number | null;
  customerName: string | null;
  customerType: CustomerType | null;
}

export interface SalesSummaryReport {
  totalOrders: number;
  confirmedOrders: number;
  completedOrders: number;
  cancelledOrders: number;
  totalSalesAmount: number;
  totalPaidAmount: number;
  totalOutstandingAmount: number;
  partiallyPaidOrders: number;
}

export interface SalesOrderItemRequest {
  inventoryItemId: number;
  quantity: number;
  unitPrice: number;
  discountAmount?: number;
  taxAmount?: number;
}

export interface SalesOrderRequest {
  customerId: number;
  orderDate: string;
  deliveryDate?: string;
  discountAmount?: number;
  notes?: string;
  items: SalesOrderItemRequest[];
}

export interface SalesOrderUpdateRequest {
  deliveryDate?: string;
  discountAmount?: number;
  notes?: string;
}

export interface SalesPaymentRequest {
  amount: number;
  notes?: string;
}

// ---------------------------------------------------------------------------
// Order Creation Helpers (exact parity with SalesServiceImpl.createOrder)
// ---------------------------------------------------------------------------

export interface SalesOrderItemFormRow {
  rowId: string;
  inventoryItemId: string;
  quantity: string;
  unitPrice: string;
  discountAmount: string;
  taxAmount: string;
}

export interface SalesOrderFormValues {
  customerId: string;
  orderDate: string;
  deliveryDate: string;
  discountAmount: string;
  notes: string;
  items: SalesOrderItemFormRow[];
}

export function todayIsoDate(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function createEmptyOrderItemRow(): SalesOrderItemFormRow {
  return {
    rowId: `${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
    inventoryItemId: '',
    quantity: '',
    unitPrice: '',
    discountAmount: '0',
    taxAmount: '0',
  };
}

export function createEmptySalesOrderForm(): SalesOrderFormValues {
  return {
    customerId: '',
    orderDate: todayIsoDate(),
    deliveryDate: '',
    discountAmount: '0',
    notes: '',
    items: [createEmptyOrderItemRow()],
  };
}

function round2(n: number): number {
  return Math.round((n + Number.EPSILON) * 100) / 100;
}

function parseOrZero(raw: string): number {
  const n = Number.parseFloat(raw.trim());
  return Number.isFinite(n) ? n : 0;
}

export interface LinePreview {
  lineSubtotal: number;
  discount: number;
  tax: number;
  lineTotal: number;
}

export interface OrderPreviewTotals {
  lines: LinePreview[];
  subtotal: number;
  totalItemDiscounts: number;
  orderDiscount: number;
  totalDiscount: number;
  totalTax: number;
  totalAmount: number;
}

/** Exact replica of SalesServiceImpl.createOrder arithmetic for live preview. */
export function calculateSalesOrderPreview(values: SalesOrderFormValues): OrderPreviewTotals {
  const lines: LinePreview[] = values.items.map((row) => {
    const qty = Math.max(0, parseOrZero(row.quantity));
    const price = Math.max(0, parseOrZero(row.unitPrice));
    const discount = Math.max(0, parseOrZero(row.discountAmount));
    const tax = Math.max(0, parseOrZero(row.taxAmount));
    const lineSubtotal = round2(qty * price);
    const lineTotal = round2(round2(lineSubtotal - discount) + tax);
    return { lineSubtotal, discount, tax, lineTotal };
  });

  const subtotal = round2(lines.reduce((s, l) => s + l.lineSubtotal, 0));
  const totalItemDiscounts = round2(lines.reduce((s, l) => s + l.discount, 0));
  const orderDiscount = Math.max(0, round2(parseOrZero(values.discountAmount)));
  const totalDiscount = round2(totalItemDiscounts + orderDiscount);
  const totalTax = round2(lines.reduce((s, l) => s + l.tax, 0));
  const rawTotal = round2(subtotal - totalDiscount + totalTax);
  const totalAmount = rawTotal < 0 ? 0 : rawTotal;

  return {
    lines,
    subtotal,
    totalItemDiscounts,
    orderDiscount,
    totalDiscount,
    totalTax,
    totalAmount,
  };
}

export function getItemDiscountsSum(order: SalesOrder): number {
  return round2(
    (order.items ?? []).reduce((sum, item) => sum + Number(item.discountAmount ?? 0), 0),
  );
}

export function getOrderLevelDiscount(order: SalesOrder): number {
  const diff = round2(Number(order.discountAmount ?? 0) - getItemDiscountsSum(order));
  return diff > 0 ? diff : 0;
}

export function canEditSalesOrder(order: SalesOrder): boolean {
  return order.orderStatus === 'DRAFT';
}

export function canConfirmSalesOrder(order: SalesOrder): boolean {
  return order.orderStatus === 'DRAFT' && !order.stockDeducted;
}

export function canCompleteSalesOrder(order: SalesOrder): boolean {
  return order.orderStatus === 'CONFIRMED' || order.orderStatus === 'PROCESSING';
}

export function canCancelSalesOrder(order: SalesOrder): boolean {
  return (
    order.orderStatus === 'DRAFT' ||
    order.orderStatus === 'CONFIRMED' ||
    order.orderStatus === 'PROCESSING'
  );
}

export function canRecordPayment(order: SalesOrder): boolean {
  return order.orderStatus !== 'CANCELLED' && Number(order.outstandingAmount ?? 0) > 0;
}

// ---------------------------------------------------------------------------
// Sellable Inventory Filtering (strictly based on backend ownershipType)
// ---------------------------------------------------------------------------

export interface SellableInventoryResult {
  sellableItems: InventoryItem[];
  ownershipUnavailable: boolean;
  excludedCounts: {
    inactive: number;
    farmerOwned: number;
    unknownOwnership: number;
  };
}

/**
 * Filters inventory items to strictly active MILL_OWNED products.
 * Never infers ownership from name, category, code, or stock level.
 * If backend InventoryItemResponseDTO omits ownershipType, items are NOT
 * assumed to be sellable and ownershipUnavailable is flagged true.
 */
export function filterSellableInventoryItems(items: InventoryItem[]): SellableInventoryResult {
  const sellableItems: InventoryItem[] = [];
  let inactive = 0;
  let farmerOwned = 0;
  let unknownOwnership = 0;
  let activeCount = 0;
  let activeWithOwnership = 0;

  for (const item of items) {
    if (item.active !== true) {
      inactive += 1;
      continue;
    }

    activeCount += 1;
    const ownership = typeof item.ownershipType === 'string' ? item.ownershipType.trim() : '';

    if (!ownership) {
      unknownOwnership += 1;
      continue;
    }

    activeWithOwnership += 1;

    if (ownership === 'MILL_OWNED') {
      sellableItems.push(item);
    } else if (ownership === 'FARMER_OWNED') {
      farmerOwned += 1;
    } else {
      unknownOwnership += 1;
    }
  }

  return {
    sellableItems,
    ownershipUnavailable: activeCount > 0 && activeWithOwnership === 0,
    excludedCounts: {
      inactive,
      farmerOwned,
      unknownOwnership,
    },
  };
}

// ---------------------------------------------------------------------------
// Expected Delivery Date validation (strictly local calendar date, no UTC shift)
// ---------------------------------------------------------------------------

const ISO_DATE_REGEX = /^\d{4}-\d{2}-\d{2}$/;

/**
 * Validates an expected delivery date against the current local date (yyyy-MM-dd).
 * If `originalDate` is provided (editing an existing draft) and the value is unchanged,
 * an existing past date is preserved without failing or silently altering saved data.
 */
export function validateExpectedDeliveryDate(
  rawDate: string,
  options?: { originalDate?: string | null; today?: string },
): string | null {
  const trimmed = rawDate.trim();
  if (!trimmed) return null;

  if (!ISO_DATE_REGEX.test(trimmed)) {
    return 'Expected delivery date must be in YYYY-MM-DD format.';
  }

  // Verify real calendar date using local components (no UTC conversion)
  const [y, m, d] = trimmed.split('-').map((part) => Number.parseInt(part, 10));
  const check = new Date(y, m - 1, d);
  if (
    check.getFullYear() !== y ||
    check.getMonth() !== m - 1 ||
    check.getDate() !== d
  ) {
    return 'Enter a valid calendar date for expected delivery.';
  }

  const original = options?.originalDate?.trim() ?? '';
  if (original && trimmed === original) {
    return null;
  }

  const today = options?.today ?? todayIsoDate();
  if (trimmed < today) {
    return `Expected delivery date cannot be before today (${today}).`;
  }

  return null;
}
