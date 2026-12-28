import type { OwnershipType } from './milling';

/**
 * Exact TypeScript types mirroring backend Inventory DTOs and enums:
 * - com.ricemill.management.inventory.enums.InventoryCategory
 * - com.ricemill.management.inventory.enums.UnitOfMeasurement
 * - com.ricemill.management.inventory.enums.TransactionType
 * - com.ricemill.management.inventory.enums.ReferenceType
 * - com.ricemill.management.inventory.dto.request.InventoryItemRequestDTO
 * - com.ricemill.management.inventory.dto.request.StockOperationRequestDTO
 * - com.ricemill.management.inventory.dto.request.StockAdjustmentRequestDTO
 * - com.ricemill.management.inventory.dto.response.InventoryItemResponseDTO
 * - com.ricemill.management.inventory.dto.response.InventoryTransactionResponseDTO
 * - com.ricemill.management.inventory.dto.response.StockUpdateResponseDTO
 * - com.ricemill.management.inventory.dto.report.InventorySummaryDTO
 */

export type InventoryCategory =
  | 'PADDY'
  | 'HEAD_RICE'
  | 'BROKEN_RICE'
  | 'RICE_BRAN'
  | 'RICE_HUSK'
  | 'GUNNY_BAGS'
  | 'PACKAGING_MATERIALS'
  | 'OTHER';

export type UnitOfMeasurement = 'KG' | 'QUINTAL' | 'BAG' | 'PIECE';

export type TransactionType = 'STOCK_IN' | 'STOCK_OUT' | 'ADJUSTMENT';

export type ReferenceType = 'MANUAL' | 'MILLING' | 'PURCHASE' | 'SALE' | 'ADJUSTMENT';

export type StockOperationMode = 'STOCK_IN' | 'STOCK_OUT' | 'ADJUSTMENT';

export type StockHealthStatus = 'OUT_OF_STOCK' | 'LOW_STOCK' | 'OVER_MAX' | 'IN_STOCK';

export const INVENTORY_CATEGORIES: InventoryCategory[] = [
  'PADDY',
  'HEAD_RICE',
  'BROKEN_RICE',
  'RICE_BRAN',
  'RICE_HUSK',
  'GUNNY_BAGS',
  'PACKAGING_MATERIALS',
  'OTHER',
];

export const MILLING_LINKED_CATEGORIES: ReadonlySet<InventoryCategory> = new Set([
  'HEAD_RICE',
  'BROKEN_RICE',
  'RICE_BRAN',
  'RICE_HUSK',
]);

export const INVENTORY_CATEGORY_LABELS: Record<InventoryCategory, string> = {
  PADDY: 'Paddy',
  HEAD_RICE: 'Head Rice',
  BROKEN_RICE: 'Broken Rice',
  RICE_BRAN: 'Rice Bran',
  RICE_HUSK: 'Rice Husk',
  GUNNY_BAGS: 'Gunny Bags',
  PACKAGING_MATERIALS: 'Packaging Materials',
  OTHER: 'Other',
};

export const UNIT_OF_MEASUREMENT_OPTIONS: UnitOfMeasurement[] = [
  'KG',
  'QUINTAL',
  'BAG',
  'PIECE',
];

export const UNIT_LABELS: Record<UnitOfMeasurement, string> = {
  KG: 'Kilogram (KG)',
  QUINTAL: 'Quintal (100 KG)',
  BAG: 'Bag',
  PIECE: 'Piece',
};

export const UNIT_SHORT_LABELS: Record<UnitOfMeasurement, string> = {
  KG: 'kg',
  QUINTAL: 'qtl',
  BAG: 'bag',
  PIECE: 'pc',
};

export const TRANSACTION_TYPES: TransactionType[] = ['STOCK_IN', 'STOCK_OUT', 'ADJUSTMENT'];

export const TRANSACTION_TYPE_LABELS: Record<TransactionType, string> = {
  STOCK_IN: 'Stock In',
  STOCK_OUT: 'Stock Out',
  ADJUSTMENT: 'Adjustment',
};

export const REFERENCE_TYPES: ReferenceType[] = [
  'MANUAL',
  'MILLING',
  'PURCHASE',
  'SALE',
  'ADJUSTMENT',
];

export const REFERENCE_TYPE_LABELS: Record<ReferenceType, string> = {
  MANUAL: 'Manual',
  MILLING: 'Milling Batch',
  PURCHASE: 'Procurement',
  SALE: 'Sale Order',
  ADJUSTMENT: 'Stock Adjustment',
};

/**
 * Mirrors InventoryItemResponseDTO.
 * Note: ownershipType is optional because the backend DTO does not expose it yet.
 * When present, only active MILL_OWNED items are eligible for sale.
 */
export interface InventoryItem {
  id: number;
  itemCode: string;
  itemName: string;
  category: InventoryCategory;
  ownershipType?: OwnershipType | string | null;
  unitOfMeasurement: UnitOfMeasurement;
  currentStock: number;
  minimumStockLevel: number;
  maximumStockLevel: number;
  unitCost: number;
  stockValue: number;
  lowStock: boolean;
  active: boolean;
  createdAt: string;
  updatedAt: string;
}

/** Mirrors InventoryItemRequestDTO. */
export interface InventoryItemRequest {
  itemCode?: string;
  itemName: string;
  category: InventoryCategory;
  unitOfMeasurement: UnitOfMeasurement;
  openingStock?: number;
  minimumStockLevel: number;
  maximumStockLevel: number;
  unitCost: number;
  ownershipType?: OwnershipType;
}

/** Mirrors StockOperationRequestDTO (stock-in / stock-out). */
export interface StockOperationRequest {
  quantity: number;
  unitCost?: number;
  referenceType?: ReferenceType;
  referenceId?: number;
  notes?: string;
}

/** Mirrors StockAdjustmentRequestDTO (physical count correction). */
export interface StockAdjustmentRequest {
  newQuantity: number;
  reason: string;
  unitCost?: number;
}

/** Mirrors InventoryTransactionResponseDTO. */
export interface InventoryTransaction {
  id: number;
  inventoryItemId: number;
  itemCode: string;
  itemName: string;
  transactionType: TransactionType;
  quantity: number;
  unitCost: number;
  totalCost: number;
  transactionDate: string;
  referenceType: ReferenceType;
  referenceId: number | null;
  notes: string | null;
  createdAt: string;
}

/** Mirrors StockUpdateResponseDTO. */
export interface StockUpdateResult {
  item: InventoryItem;
  transaction: InventoryTransaction;
  previousStock: number;
}

/** Mirrors InventorySummaryDTO from GET /api/v1/reports/inventory/summary. */
export interface InventorySummary {
  totalItems: number;
  lowStockItemsCount: number;
  totalStockValue: number;
  totalMinimumStock: number;
  totalMaximumStock: number;
}

/** Derived UI status strictly from actual item stock thresholds. */
export function getStockHealthStatus(item: InventoryItem): StockHealthStatus {
  const current = Number(item.currentStock ?? 0);
  const min = Number(item.minimumStockLevel ?? 0);
  const max = Number(item.maximumStockLevel ?? 0);

  if (current <= 0) return 'OUT_OF_STOCK';
  if (item.lowStock || current <= min) return 'LOW_STOCK';
  if (max > 0 && current > max) return 'OVER_MAX';
  return 'IN_STOCK';
}

export function formatStockQuantity(
  value: number | null | undefined,
  unit: UnitOfMeasurement | string | null | undefined,
): string {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '—';
  const num = Number(value);
  const formatted = new Intl.NumberFormat('en-IN', {
    minimumFractionDigits: 0,
    maximumFractionDigits: 3,
  }).format(num);

  if (!unit) return formatted;
  const short = UNIT_SHORT_LABELS[unit as UnitOfMeasurement];
  if (short) return `${formatted} ${short}`;
  return `${formatted} ${unit}`;
}

export function isWeightBasedUnit(unit: UnitOfMeasurement | string): boolean {
  return unit === 'KG' || unit === 'QUINTAL';
}

// ---------------------------------------------------------------------------
// Item create / edit form helpers
// ---------------------------------------------------------------------------

export interface InventoryItemFormValues {
  itemCode: string;
  itemName: string;
  category: InventoryCategory;
  unitOfMeasurement: UnitOfMeasurement;
  openingStock: string;
  minimumStockLevel: string;
  maximumStockLevel: string;
  unitCost: string;
  ownershipType: '' | OwnershipType;
}

export type InventoryItemFormErrors = Partial<Record<keyof InventoryItemFormValues, string>>;

export function createEmptyInventoryItemForm(): InventoryItemFormValues {
  return {
    itemCode: '',
    itemName: '',
    category: 'PADDY',
    unitOfMeasurement: 'KG',
    openingStock: '0',
    minimumStockLevel: '0',
    maximumStockLevel: '1000',
    unitCost: '0',
    ownershipType: 'MILL_OWNED',
  };
}

export function inventoryItemToFormValues(item: InventoryItem): InventoryItemFormValues {
  return {
    itemCode: item.itemCode ?? '',
    itemName: item.itemName ?? '',
    category: item.category,
    unitOfMeasurement: item.unitOfMeasurement,
    openingStock: '',
    minimumStockLevel: String(item.minimumStockLevel ?? 0),
    maximumStockLevel: String(item.maximumStockLevel ?? 0),
    unitCost: String(item.unitCost ?? 0),
    // Backend InventoryItemResponseDTO does not expose ownershipType yet.
    // Leaving blank on edit preserves the server's existing ownershipType value.
    ownershipType: '',
  };
}

function roundTo(value: number, decimals: number): number {
  const factor = 10 ** decimals;
  return Math.round((value + Number.EPSILON) * factor) / factor;
}

function hasValidPrecision(raw: string, maxInt: number, maxFrac: number): boolean {
  const regex = new RegExp(`^\\d{1,${maxInt}}(\\.\\d{1,${maxFrac}})?$`);
  return regex.test(raw.trim());
}

export function validateInventoryItemForm(
  values: InventoryItemFormValues,
  mode: 'create' | 'edit',
): InventoryItemFormErrors {
  const errors: InventoryItemFormErrors = {};

  const code = values.itemCode.trim();
  if (code.length > 30) {
    errors.itemCode = 'Item code must not exceed 30 characters.';
  }

  const name = values.itemName.trim();
  if (!name) {
    errors.itemName = 'Item name is required.';
  } else if (name.length > 150) {
    errors.itemName = 'Item name must not exceed 150 characters.';
  }

  if (mode === 'create' && values.openingStock.trim() !== '') {
    const raw = values.openingStock.trim();
    const num = Number.parseFloat(raw);
    if (!Number.isFinite(num) || num < 0) {
      errors.openingStock = 'Opening stock must be zero or greater.';
    } else if (!hasValidPrecision(raw, 9, 3)) {
      errors.openingStock = 'Use up to 9 digits and 3 decimal places.';
    }
  }

  const minRaw = values.minimumStockLevel.trim();
  const minVal = Number.parseFloat(minRaw);
  if (!minRaw || !Number.isFinite(minVal) || minVal < 0) {
    errors.minimumStockLevel = 'Minimum stock level must be zero or greater.';
  } else if (!hasValidPrecision(minRaw, 9, 3)) {
    errors.minimumStockLevel = 'Use up to 9 digits and 3 decimal places.';
  }

  const maxRaw = values.maximumStockLevel.trim();
  const maxVal = Number.parseFloat(maxRaw);
  if (!maxRaw || !Number.isFinite(maxVal) || maxVal <= 0) {
    errors.maximumStockLevel = 'Maximum stock level must be greater than zero.';
  } else if (!hasValidPrecision(maxRaw, 9, 3)) {
    errors.maximumStockLevel = 'Use up to 9 digits and 3 decimal places.';
  } else if (Number.isFinite(minVal) && minVal >= 0 && maxVal < minVal) {
    errors.maximumStockLevel = 'Maximum stock level must not be less than minimum stock level.';
  }

  const costRaw = values.unitCost.trim();
  const costVal = Number.parseFloat(costRaw);
  if (!costRaw || !Number.isFinite(costVal) || costVal < 0) {
    errors.unitCost = 'Unit cost must be zero or greater.';
  } else if (!hasValidPrecision(costRaw, 10, 2)) {
    errors.unitCost = 'Use up to 10 digits and 2 decimal places.';
  }

  if (
    values.ownershipType !== '' &&
    values.ownershipType !== 'MILL_OWNED' &&
    values.ownershipType !== 'FARMER_OWNED'
  ) {
    errors.ownershipType = 'Ownership type must be Mill Owned or Farmer Owned.';
  }

  return errors;
}

export function normalizeInventoryItemPayload(
  values: InventoryItemFormValues,
  mode: 'create' | 'edit',
): InventoryItemRequest {
  const payload: InventoryItemRequest = {
    itemName: values.itemName.trim(),
    category: values.category,
    unitOfMeasurement: values.unitOfMeasurement,
    minimumStockLevel: roundTo(Number.parseFloat(values.minimumStockLevel.trim()), 3),
    maximumStockLevel: roundTo(Number.parseFloat(values.maximumStockLevel.trim()), 3),
    unitCost: roundTo(Number.parseFloat(values.unitCost.trim()), 2),
  };

  const trimmedCode = values.itemCode.trim();
  if (trimmedCode) {
    payload.itemCode = trimmedCode.toUpperCase();
  }

  if (mode === 'create' && values.openingStock.trim() !== '') {
    payload.openingStock = roundTo(Number.parseFloat(values.openingStock.trim()), 3);
  }

  if (values.ownershipType === 'MILL_OWNED' || values.ownershipType === 'FARMER_OWNED') {
    payload.ownershipType = values.ownershipType;
  }

  return payload;
}

// ---------------------------------------------------------------------------
// Stock operation & adjustment form helpers
// ---------------------------------------------------------------------------

export interface StockOperationFormValues {
  quantity: string;
  unitCost: string;
  referenceType: ReferenceType;
  referenceId: string;
  notes: string;
}

export type StockOperationFormErrors = Partial<Record<keyof StockOperationFormValues, string>>;

export function validateStockOperationForm(
  values: StockOperationFormValues,
  mode: StockOperationMode,
  item: InventoryItem,
): StockOperationFormErrors {
  const errors: StockOperationFormErrors = {};
  const current = Number(item.currentStock ?? 0);
  const max = Number(item.maximumStockLevel ?? 0);

  const qtyRaw = values.quantity.trim();
  const qty = Number.parseFloat(qtyRaw);

  if (mode === 'ADJUSTMENT') {
    if (!qtyRaw || !Number.isFinite(qty) || qty < 0) {
      errors.quantity = 'New counted quantity must be zero or greater.';
    } else if (!hasValidPrecision(qtyRaw, 9, 3)) {
      errors.quantity = 'Use up to 9 digits and 3 decimal places.';
    } else if (roundTo(qty, 3) === roundTo(current, 3)) {
      errors.quantity = 'New quantity equals current stock; nothing to adjust.';
    }
  } else {
    if (!qtyRaw || !Number.isFinite(qty) || qty <= 0) {
      errors.quantity = 'Quantity must be greater than zero.';
    } else if (!hasValidPrecision(qtyRaw, 9, 3)) {
      errors.quantity = 'Use up to 9 digits and 3 decimal places.';
    } else if (mode === 'STOCK_OUT' && roundTo(qty, 3) > roundTo(current, 3)) {
      errors.quantity = `Cannot reduce by more than current stock (${formatStockQuantity(current, item.unitOfMeasurement)}).`;
    } else if (
      mode === 'STOCK_IN' &&
      max > 0 &&
      roundTo(current + qty, 3) > roundTo(max, 3)
    ) {
      errors.quantity = `Resulting stock (${formatStockQuantity(roundTo(current + qty, 3), item.unitOfMeasurement)}) exceeds max level (${formatStockQuantity(max, item.unitOfMeasurement)}).`;
    }
  }

  const costRaw = values.unitCost.trim();
  if (costRaw !== '') {
    const cost = Number.parseFloat(costRaw);
    if (!Number.isFinite(cost) || cost < 0) {
      errors.unitCost = 'Unit cost must be zero or greater.';
    } else if (!hasValidPrecision(costRaw, 10, 2)) {
      errors.unitCost = 'Use up to 10 digits and 2 decimal places.';
    }
  }

  if (mode !== 'ADJUSTMENT' && values.referenceId.trim() !== '') {
    if (!/^\d+$/.test(values.referenceId.trim())) {
      errors.referenceId = 'Reference ID must be a positive integer.';
    }
  }

  const notes = values.notes.trim();
  if (mode === 'ADJUSTMENT' && !notes) {
    errors.notes = 'Adjustment reason is required for auditability.';
  } else if (notes.length > 500) {
    errors.notes = 'Notes/reason must not exceed 500 characters.';
  }

  return errors;
}

export function previewResultingStock(
  currentStock: number,
  quantityRaw: string,
  mode: StockOperationMode,
): { valid: boolean; resultingStock: number; delta: number } {
  const trimmed = quantityRaw.trim();
  const num = Number.parseFloat(trimmed);
  if (!trimmed || !Number.isFinite(num)) {
    return { valid: false, resultingStock: currentStock, delta: 0 };
  }
  if (mode === 'STOCK_IN') {
    const resulting = roundTo(currentStock + num, 3);
    return { valid: num > 0, resultingStock: resulting, delta: roundTo(num, 3) };
  }
  if (mode === 'STOCK_OUT') {
    const resulting = roundTo(currentStock - num, 3);
    return { valid: num > 0 && resulting >= 0, resultingStock: resulting, delta: roundTo(-num, 3) };
  }
  const delta = roundTo(num - currentStock, 3);
  return { valid: num >= 0 && delta !== 0, resultingStock: roundTo(num, 3), delta };
}
