/**
 * Exact TypeScript types mirroring backend Procurement DTOs and enums:
 * - com.ricemill.management.procurement.enums.PaymentStatus
 * - com.ricemill.management.procurement.dto.request.ProcurementRequestDTO
 * - com.ricemill.management.procurement.dto.response.ProcurementResponseDTO
 * - com.ricemill.management.procurement.dto.response.FarmerProcurementSummaryDTO
 */

export type PaymentStatus = 'UNPAID' | 'PARTIALLY_PAID' | 'PAID';

export interface Procurement {
  id: number;
  procurementCode: string;
  farmerId: number;
  farmerName: string;
  farmerPhoneNumber: string | null;
  procurementDate: string; // yyyy-MM-dd
  paddyVariety: string;
  grossWeight: number;
  tareWeight: number;
  netWeight: number;
  pricePerKg: number;
  totalAmount: number;
  paidAmount: number;
  balanceAmount: number;
  paymentStatus: PaymentStatus;
  vehicleNumber: string | null;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ProcurementRequest {
  farmerId: number;
  procurementDate: string;
  paddyVariety: string;
  grossWeight: number;
  tareWeight: number;
  pricePerKg: number;
  paidAmount?: number;
  vehicleNumber?: string;
  notes?: string;
}

export interface FarmerProcurementSummary {
  farmerId: number;
  farmerName: string;
  totalProcurementCount: number;
  totalNetWeight: number;
  totalProcurementAmount: number;
  totalPaidAmount: number;
  totalBalanceAmount: number;
}

export interface ProcurementFormValues {
  farmerId: string;
  procurementDate: string;
  paddyVariety: string;
  grossWeight: string;
  tareWeight: string;
  pricePerKg: string;
  paidAmount: string;
  vehicleNumber: string;
  notes: string;
}

export type ProcurementFormErrors = Partial<Record<keyof ProcurementFormValues, string>>;

export interface ProcurementPreviewTotals {
  netWeight: number;
  totalAmount: number;
  paidAmount: number;
  balanceAmount: number;
  paymentStatus: PaymentStatus;
  isValid: boolean;
}

export const PAYMENT_STATUS_LABELS: Record<PaymentStatus, string> = {
  UNPAID: 'Unpaid',
  PARTIALLY_PAID: 'Partially Paid',
  PAID: 'Paid',
};

export const COMMON_PADDY_VARIETIES = [
  'BPT-5204',
  'Sona Masoori',
  'RNR-15048',
  'MTU-1010',
  'HMT',
  'IR-64',
  'Jai Sri Ram',
] as const;

export function todayIsoDate(): string {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function createEmptyProcurementForm(): ProcurementFormValues {
  return {
    farmerId: '',
    procurementDate: todayIsoDate(),
    paddyVariety: '',
    grossWeight: '',
    tareWeight: '0',
    pricePerKg: '',
    paidAmount: '0',
    vehicleNumber: '',
    notes: '',
  };
}

export function procurementToFormValues(procurement: Procurement): ProcurementFormValues {
  return {
    farmerId: String(procurement.farmerId),
    procurementDate: procurement.procurementDate,
    paddyVariety: procurement.paddyVariety ?? '',
    grossWeight: String(procurement.grossWeight),
    tareWeight: String(procurement.tareWeight),
    pricePerKg: String(procurement.pricePerKg),
    paidAmount: String(procurement.paidAmount),
    vehicleNumber: procurement.vehicleNumber ?? '',
    notes: procurement.notes ?? '',
  };
}

function roundTo(value: number, decimals: number): number {
  const factor = 10 ** decimals;
  return Math.round((value + Number.EPSILON) * factor) / factor;
}

function hasValidPrecision(raw: string, maxIntegerDigits: number, maxFractionDigits: number): boolean {
  const pattern = new RegExp(`^\\d{1,${maxIntegerDigits}}(\\.\\d{1,${maxFractionDigits}})?$`);
  return pattern.test(raw.trim());
}

/**
 * Computes a live preview matching the backend formula (server always recalculates authoritatively).
 */
export function calculateProcurementPreview(values: ProcurementFormValues): ProcurementPreviewTotals {
  const gross = Number.parseFloat(values.grossWeight);
  const tare = values.tareWeight.trim() === '' ? 0 : Number.parseFloat(values.tareWeight);
  const rate = Number.parseFloat(values.pricePerKg);
  const paid = values.paidAmount.trim() === '' ? 0 : Number.parseFloat(values.paidAmount);

  if (!Number.isFinite(gross) || !Number.isFinite(tare) || !Number.isFinite(rate) || !Number.isFinite(paid)) {
    return {
      netWeight: 0,
      totalAmount: 0,
      paidAmount: 0,
      balanceAmount: 0,
      paymentStatus: 'UNPAID',
      isValid: false,
    };
  }

  const netWeight = roundTo(gross - tare, 3);
  const totalAmount = roundTo(Math.max(0, netWeight) * Math.max(0, rate), 2);
  const safePaid = roundTo(Math.max(0, paid), 2);
  const balanceAmount = roundTo(totalAmount - safePaid, 2);

  let paymentStatus: PaymentStatus = 'UNPAID';
  if (safePaid > 0 && totalAmount > 0 && safePaid >= totalAmount) {
    paymentStatus = 'PAID';
  } else if (safePaid > 0 && safePaid < totalAmount) {
    paymentStatus = 'PARTIALLY_PAID';
  }

  return {
    netWeight,
    totalAmount,
    paidAmount: safePaid,
    balanceAmount,
    paymentStatus,
    isValid: gross > 0 && tare >= 0 && tare <= gross && rate > 0 && safePaid >= 0 && safePaid <= totalAmount,
  };
}

export function validateProcurementForm(values: ProcurementFormValues): ProcurementFormErrors {
  const errors: ProcurementFormErrors = {};

  if (!values.farmerId.trim() || !/^\d+$/.test(values.farmerId.trim())) {
    errors.farmerId = 'Please select an active farmer.';
  }

  if (!values.procurementDate.trim()) {
    errors.procurementDate = 'Procurement date is required.';
  } else if (!/^\d{4}-\d{2}-\d{2}$/.test(values.procurementDate.trim())) {
    errors.procurementDate = 'Use date format yyyy-MM-dd.';
  }

  const variety = values.paddyVariety.trim();
  if (!variety) {
    errors.paddyVariety = 'Paddy variety is required.';
  } else if (variety.length > 100) {
    errors.paddyVariety = 'Paddy variety must not exceed 100 characters.';
  }

  const grossRaw = values.grossWeight.trim();
  const gross = Number.parseFloat(grossRaw);
  if (!grossRaw || !Number.isFinite(gross) || gross <= 0) {
    errors.grossWeight = 'Gross weight must be greater than zero.';
  } else if (!hasValidPrecision(grossRaw, 9, 3)) {
    errors.grossWeight = 'Use up to 9 digits and 3 decimal places.';
  }

  const tareRaw = values.tareWeight.trim();
  const tare = Number.parseFloat(tareRaw);
  if (!tareRaw || !Number.isFinite(tare) || tare < 0) {
    errors.tareWeight = 'Tare weight must be zero or greater.';
  } else if (!hasValidPrecision(tareRaw, 9, 3)) {
    errors.tareWeight = 'Use up to 9 digits and 3 decimal places.';
  } else if (Number.isFinite(gross) && tare > gross) {
    errors.tareWeight = 'Tare weight cannot exceed gross weight.';
  }

  const rateRaw = values.pricePerKg.trim();
  const rate = Number.parseFloat(rateRaw);
  if (!rateRaw || !Number.isFinite(rate) || rate <= 0) {
    errors.pricePerKg = 'Price per kg must be greater than zero.';
  } else if (!hasValidPrecision(rateRaw, 10, 2)) {
    errors.pricePerKg = 'Use up to 10 digits and 2 decimal places.';
  }

  const paidRaw = values.paidAmount.trim();
  if (paidRaw !== '') {
    const paid = Number.parseFloat(paidRaw);
    if (!Number.isFinite(paid) || paid < 0) {
      errors.paidAmount = 'Paid amount must be zero or greater.';
    } else if (!hasValidPrecision(paidRaw, 12, 2)) {
      errors.paidAmount = 'Use up to 12 digits and 2 decimal places.';
    } else if (Number.isFinite(gross) && Number.isFinite(tare) && Number.isFinite(rate) && tare <= gross && rate > 0) {
      const total = roundTo(roundTo(gross - tare, 3) * rate, 2);
      if (paid > total) {
        errors.paidAmount = `Paid amount cannot exceed total amount (${total.toFixed(2)}).`;
      }
    }
  }

  if (values.vehicleNumber.trim().length > 20) {
    errors.vehicleNumber = 'Vehicle number must not exceed 20 characters.';
  }

  if (values.notes.trim().length > 500) {
    errors.notes = 'Notes must not exceed 500 characters.';
  }

  return errors;
}

export function normalizeProcurementPayload(values: ProcurementFormValues): ProcurementRequest {
  const vehicle = values.vehicleNumber.trim();
  const notes = values.notes.trim();
  const paidRaw = values.paidAmount.trim();

  const payload: ProcurementRequest = {
    farmerId: Number.parseInt(values.farmerId.trim(), 10),
    procurementDate: values.procurementDate.trim(),
    paddyVariety: values.paddyVariety.trim(),
    grossWeight: roundTo(Number.parseFloat(values.grossWeight.trim()), 3),
    tareWeight: roundTo(Number.parseFloat(values.tareWeight.trim()), 3),
    pricePerKg: roundTo(Number.parseFloat(values.pricePerKg.trim()), 2),
    paidAmount: paidRaw === '' ? 0 : roundTo(Number.parseFloat(paidRaw), 2),
  };

  if (vehicle) payload.vehicleNumber = vehicle;
  if (notes) payload.notes = notes;

  return payload;
}

export function procurementToRequestPayload(
  procurement: Procurement,
  overrides: Partial<ProcurementRequest> = {},
): ProcurementRequest {
  const payload: ProcurementRequest = {
    farmerId: procurement.farmerId,
    procurementDate: procurement.procurementDate,
    paddyVariety: procurement.paddyVariety,
    grossWeight: procurement.grossWeight,
    tareWeight: procurement.tareWeight,
    pricePerKg: procurement.pricePerKg,
    paidAmount: procurement.paidAmount,
    ...overrides,
  };
  if (procurement.vehicleNumber && overrides.vehicleNumber === undefined) {
    payload.vehicleNumber = procurement.vehicleNumber;
  }
  if (procurement.notes && overrides.notes === undefined) {
    payload.notes = procurement.notes;
  }
  return payload;
}
