import type { PaymentStatus } from './procurement';

/**
 * Exact TypeScript types mirroring backend Milling DTOs and enums:
 * - com.ricemill.management.milling.enums.MillingType
 * - com.ricemill.management.milling.enums.OwnershipType
 * - com.ricemill.management.milling.dto.request.MillingBatchRequestDTO
 * - com.ricemill.management.milling.dto.response.MillingBatchResponseDTO
 * - com.ricemill.management.milling.dto.response.FarmerMillingSummaryDTO
 * - com.ricemill.management.inventory.dto.response.MillingBatchInventoryResponseDTO
 */

export type MillingType = 'DIRECT_PROCUREMENT' | 'CUSTOM_MILLING';
export type OwnershipType = 'MILL_OWNED' | 'FARMER_OWNED';

export type MillingOutputCategory = 'HEAD_RICE' | 'BROKEN_RICE' | 'RICE_BRAN' | 'RICE_HUSK';

export const MILLING_OUTPUT_CATEGORIES: MillingOutputCategory[] = [
  'HEAD_RICE',
  'BROKEN_RICE',
  'RICE_BRAN',
  'RICE_HUSK',
];

export const MILLING_OUTPUT_LABELS: Record<MillingOutputCategory, string> = {
  HEAD_RICE: 'Head Rice',
  BROKEN_RICE: 'Broken Rice',
  RICE_BRAN: 'Rice Bran',
  RICE_HUSK: 'Rice Husk',
};

export const MILLING_TYPE_LABELS: Record<MillingType, string> = {
  DIRECT_PROCUREMENT: 'Direct Procurement',
  CUSTOM_MILLING: 'Custom Milling',
};

export const OWNERSHIP_TYPE_LABELS: Record<OwnershipType, string> = {
  MILL_OWNED: 'Mill Owned',
  FARMER_OWNED: 'Farmer Owned',
};

export interface MillingBatch {
  id: number;
  batchCode: string;
  millingType: MillingType;
  farmerId: number;
  farmerName: string;
  farmerPhoneNumber: string | null;
  procurementId: number | null;
  procurementCode: string | null;
  millingDate: string; // yyyy-MM-dd
  paddyVariety: string;
  inputPaddyWeight: number;
  headRiceWeight: number;
  brokenRiceWeight: number;
  branWeight: number;
  huskWeight: number;
  totalOutputWeight: number;
  processingLossWeight: number;
  millingChargePerKg: number;
  totalMillingCharge: number;
  paidAmount: number;
  balanceAmount: number;
  paymentStatus: PaymentStatus;
  ownershipType: OwnershipType;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface MillingBatchRequest {
  farmerId: number;
  procurementId: number | null;
  millingType: MillingType;
  millingDate: string;
  paddyVariety: string;
  inputPaddyWeight: number;
  headRiceWeight: number;
  brokenRiceWeight: number;
  branWeight: number;
  huskWeight: number;
  millingChargePerKg?: number;
  paidAmount?: number;
  notes?: string;
}

export interface FarmerMillingSummary {
  farmerId: number;
  farmerName: string;
  totalBatchCount: number;
  totalInputPaddyWeight: number;
  totalOutputWeight: number;
  totalMillingCharge: number;
  totalPaidAmount: number;
  totalBalanceAmount: number;
}

export interface InventoryTransactionSnapshot {
  id: number;
  inventoryItemId: number;
  itemCode: string;
  itemName: string;
  transactionType: string;
  quantity: number;
  unitCost: number;
  totalCost: number;
  transactionDate: string;
  referenceType: string | null;
  referenceId: number | null;
  notes: string | null;
  createdAt: string;
}

export interface MillingBatchInventoryResult {
  millingBatchId: number;
  batchCode: string;
  alreadyPosted: boolean;
  itemsPosted: number;
  transactions: InventoryTransactionSnapshot[];
}

/** Minimal read-only snapshot of GET /api/v1/inventory/items for milling output availability. */
export interface InventoryItemSnapshot {
  id: number;
  itemCode: string;
  itemName: string;
  category: string;
  unitOfMeasurement: string;
  currentStock: number;
  ownershipType: string | null;
  active: boolean;
}

export interface MillingBatchFormValues {
  millingType: MillingType;
  farmerId: string;
  procurementId: string;
  millingDate: string;
  paddyVariety: string;
  inputPaddyWeight: string;
  headRiceWeight: string;
  brokenRiceWeight: string;
  branWeight: string;
  huskWeight: string;
  millingChargePerKg: string;
  paidAmount: string;
  notes: string;
}

export type MillingBatchFormErrors = Partial<Record<keyof MillingBatchFormValues, string>>;

export interface MillingPreviewTotals {
  totalOutputWeight: number;
  processingLossWeight: number;
  yieldPercent: number;
  totalMillingCharge: number;
  paidAmount: number;
  balanceAmount: number;
  paymentStatus: PaymentStatus;
  ownershipType: OwnershipType;
}

function todayIsoDate(): string {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function createEmptyMillingForm(): MillingBatchFormValues {
  return {
    millingType: 'DIRECT_PROCUREMENT',
    farmerId: '',
    procurementId: '',
    millingDate: todayIsoDate(),
    paddyVariety: '',
    inputPaddyWeight: '',
    headRiceWeight: '0',
    brokenRiceWeight: '0',
    branWeight: '0',
    huskWeight: '0',
    millingChargePerKg: '0',
    paidAmount: '0',
    notes: '',
  };
}

export function millingBatchToFormValues(batch: MillingBatch): MillingBatchFormValues {
  return {
    millingType: batch.millingType,
    farmerId: String(batch.farmerId),
    procurementId: batch.procurementId ? String(batch.procurementId) : '',
    millingDate: batch.millingDate,
    paddyVariety: batch.paddyVariety ?? '',
    inputPaddyWeight: String(batch.inputPaddyWeight),
    headRiceWeight: String(batch.headRiceWeight),
    brokenRiceWeight: String(batch.brokenRiceWeight),
    branWeight: String(batch.branWeight),
    huskWeight: String(batch.huskWeight),
    millingChargePerKg: String(batch.millingChargePerKg),
    paidAmount: String(batch.paidAmount),
    notes: batch.notes ?? '',
  };
}

function roundTo(value: number, decimals: number): number {
  const factor = 10 ** decimals;
  return Math.round((value + Number.EPSILON) * factor) / factor;
}

function parseOrZero(raw: string): number {
  const trimmed = raw.trim();
  if (!trimmed) return 0;
  const n = Number.parseFloat(trimmed);
  return Number.isFinite(n) ? n : 0;
}

function hasValidPrecision(raw: string, maxInt: number, maxFrac: number): boolean {
  const regex = new RegExp(`^\\d{1,${maxInt}}(\\.\\d{1,${maxFrac}})?$`);
  return regex.test(raw.trim());
}

/**
 * Live formula preview mirroring MillingBatchServiceImpl. Server always computes authoritative values.
 */
export function calculateMillingPreview(values: MillingBatchFormValues): MillingPreviewTotals {
  const input = parseOrZero(values.inputPaddyWeight);
  const head = parseOrZero(values.headRiceWeight);
  const broken = parseOrZero(values.brokenRiceWeight);
  const bran = parseOrZero(values.branWeight);
  const husk = parseOrZero(values.huskWeight);
  const chargePerKg = parseOrZero(values.millingChargePerKg);
  const paid = parseOrZero(values.paidAmount);

  const totalOutputWeight = roundTo(head + broken + bran + husk, 3);
  const processingLossWeight = roundTo(input - totalOutputWeight, 3);
  const yieldPercent = input > 0 ? roundTo((totalOutputWeight / input) * 100, 2) : 0;
  const totalMillingCharge = roundTo(Math.max(0, input) * Math.max(0, chargePerKg), 2);
  const safePaid = roundTo(Math.max(0, paid), 2);
  const balanceAmount = roundTo(totalMillingCharge - safePaid, 2);

  let paymentStatus: PaymentStatus = 'PAID';
  if (totalMillingCharge > 0) {
    if (safePaid <= 0) paymentStatus = 'UNPAID';
    else if (safePaid < totalMillingCharge) paymentStatus = 'PARTIALLY_PAID';
    else paymentStatus = 'PAID';
  }

  return {
    totalOutputWeight,
    processingLossWeight,
    yieldPercent,
    totalMillingCharge,
    paidAmount: safePaid,
    balanceAmount,
    paymentStatus,
    ownershipType: values.millingType === 'DIRECT_PROCUREMENT' ? 'MILL_OWNED' : 'FARMER_OWNED',
  };
}

export function validateMillingForm(
  values: MillingBatchFormValues,
  remainingProcurementWeight?: number | null,
): MillingBatchFormErrors {
  const errors: MillingBatchFormErrors = {};

  if (!values.farmerId.trim() || !/^\d+$/.test(values.farmerId.trim())) {
    errors.farmerId = 'Please select an active farmer.';
  }

  if (values.millingType === 'DIRECT_PROCUREMENT') {
    if (!values.procurementId.trim() || !/^\d+$/.test(values.procurementId.trim())) {
      errors.procurementId = 'Select a procurement for direct procurement milling.';
    }
  }

  if (!values.millingDate.trim() || !/^\d{4}-\d{2}-\d{2}$/.test(values.millingDate.trim())) {
    errors.millingDate = 'Milling date is required (yyyy-MM-dd).';
  }

  const variety = values.paddyVariety.trim();
  if (!variety) {
    errors.paddyVariety = 'Paddy variety is required.';
  } else if (variety.length > 100) {
    errors.paddyVariety = 'Paddy variety must not exceed 100 characters.';
  }

  const inputRaw = values.inputPaddyWeight.trim();
  const input = Number.parseFloat(inputRaw);
  if (!inputRaw || !Number.isFinite(input) || input <= 0) {
    errors.inputPaddyWeight = 'Input paddy weight must be greater than zero.';
  } else if (!hasValidPrecision(inputRaw, 9, 3)) {
    errors.inputPaddyWeight = 'Use up to 9 digits and 3 decimal places.';
  } else if (
    values.millingType === 'DIRECT_PROCUREMENT' &&
    remainingProcurementWeight !== null &&
    remainingProcurementWeight !== undefined &&
    input > roundTo(remainingProcurementWeight, 3)
  ) {
    errors.inputPaddyWeight = `Cannot exceed remaining procurement weight (${roundTo(remainingProcurementWeight, 3)} kg).`;
  }

  const weightFields: { key: keyof MillingBatchFormValues; label: string }[] = [
    { key: 'headRiceWeight', label: 'Head rice weight' },
    { key: 'brokenRiceWeight', label: 'Broken rice weight' },
    { key: 'branWeight', label: 'Bran weight' },
    { key: 'huskWeight', label: 'Husk weight' },
  ];

  let outputSum = 0;
  for (const field of weightFields) {
    const raw = values[field.key].trim();
    const num = Number.parseFloat(raw);
    if (!raw || !Number.isFinite(num) || num < 0) {
      errors[field.key] = `${field.label} must be zero or greater.`;
    } else if (!hasValidPrecision(raw, 9, 3)) {
      errors[field.key] = 'Use up to 9 digits and 3 decimal places.';
    } else {
      outputSum += num;
    }
  }

  if (Number.isFinite(input) && input > 0 && roundTo(outputSum, 3) > roundTo(input, 3)) {
    errors.headRiceWeight =
      errors.headRiceWeight ??
      `Total output (${roundTo(outputSum, 3)} kg) cannot exceed input paddy (${roundTo(input, 3)} kg).`;
  }

  const chargeRaw = values.millingChargePerKg.trim();
  let charge = 0;
  if (chargeRaw !== '') {
    charge = Number.parseFloat(chargeRaw);
    if (!Number.isFinite(charge) || charge < 0) {
      errors.millingChargePerKg = 'Milling charge per kg must be zero or greater.';
    } else if (!hasValidPrecision(chargeRaw, 10, 2)) {
      errors.millingChargePerKg = 'Use up to 10 digits and 2 decimal places.';
    }
  }

  const paidRaw = values.paidAmount.trim();
  if (paidRaw !== '') {
    const paid = Number.parseFloat(paidRaw);
    if (!Number.isFinite(paid) || paid < 0) {
      errors.paidAmount = 'Paid amount must be zero or greater.';
    } else if (!hasValidPrecision(paidRaw, 12, 2)) {
      errors.paidAmount = 'Use up to 12 digits and 2 decimal places.';
    } else if (Number.isFinite(input) && input > 0 && Number.isFinite(charge) && charge >= 0) {
      const totalCharge = roundTo(input * charge, 2);
      if (paid > totalCharge) {
        errors.paidAmount = `Paid amount cannot exceed total milling charge (${totalCharge.toFixed(2)}).`;
      }
    }
  }

  if (values.notes.trim().length > 500) {
    errors.notes = 'Notes must not exceed 500 characters.';
  }

  return errors;
}

export function normalizeMillingPayload(values: MillingBatchFormValues): MillingBatchRequest {
  const chargeRaw = values.millingChargePerKg.trim();
  const paidRaw = values.paidAmount.trim();
  const notes = values.notes.trim();

  const payload: MillingBatchRequest = {
    farmerId: Number.parseInt(values.farmerId.trim(), 10),
    procurementId:
      values.millingType === 'DIRECT_PROCUREMENT' && values.procurementId.trim()
        ? Number.parseInt(values.procurementId.trim(), 10)
        : null,
    millingType: values.millingType,
    millingDate: values.millingDate.trim(),
    paddyVariety: values.paddyVariety.trim(),
    inputPaddyWeight: roundTo(Number.parseFloat(values.inputPaddyWeight.trim()), 3),
    headRiceWeight: roundTo(Number.parseFloat(values.headRiceWeight.trim()), 3),
    brokenRiceWeight: roundTo(Number.parseFloat(values.brokenRiceWeight.trim()), 3),
    branWeight: roundTo(Number.parseFloat(values.branWeight.trim()), 3),
    huskWeight: roundTo(Number.parseFloat(values.huskWeight.trim()), 3),
    millingChargePerKg: chargeRaw === '' ? 0 : roundTo(Number.parseFloat(chargeRaw), 2),
    paidAmount: paidRaw === '' ? 0 : roundTo(Number.parseFloat(paidRaw), 2),
  };

  if (notes) payload.notes = notes;
  return payload;
}

export function isWeightUnit(unit: string | null | undefined): boolean {
  return unit === 'KG' || unit === 'QUINTAL';
}
