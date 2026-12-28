/**
 * Exact TypeScript types mirroring backend Customer DTOs & enums:
 * - com.ricemill.management.customer.enums.CustomerType
 * - com.ricemill.management.customer.dto.request.CustomerRequestDTO
 * - com.ricemill.management.customer.dto.request.CustomerUpdateDTO
 * - com.ricemill.management.customer.dto.response.CustomerResponseDTO
 * - com.ricemill.management.customer.dto.response.CustomerAccountSummaryDTO
 * - com.ricemill.management.sales.dto.response.SalesOrderResponseDTO (read-only link)
 */

export type CustomerType = 'WHOLESALE' | 'RETAIL' | 'DISTRIBUTOR' | 'OTHER';

export const CUSTOMER_TYPES: CustomerType[] = ['WHOLESALE', 'RETAIL', 'DISTRIBUTOR', 'OTHER'];

export const CUSTOMER_TYPE_LABELS: Record<CustomerType, string> = {
  WHOLESALE: 'Wholesale',
  RETAIL: 'Retail',
  DISTRIBUTOR: 'Distributor',
  OTHER: 'Other',
};

export interface Customer {
  id: number;
  customerCode: string;
  customerName: string;
  customerType: CustomerType;
  phoneNumber: string;
  alternatePhoneNumber: string | null;
  email: string | null;
  address: string | null;
  city: string | null;
  state: string | null;
  pincode: string | null;
  gstNumber: string | null;
  creditLimit: number | null;
  outstandingBalance: number | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
  notes: string | null;
}

/** Matches CustomerRequestDTO (POST /api/v1/customers). */
export interface CustomerRequest {
  customerName: string;
  customerType: CustomerType;
  phoneNumber: string;
  alternatePhoneNumber?: string;
  email?: string;
  address?: string;
  city?: string;
  state?: string;
  pincode?: string;
  gstNumber?: string;
  creditLimit?: number;
  notes?: string;
}

/**
 * Matches CustomerUpdateDTO (PUT /api/v1/customers/{id}).
 * Note: CustomerMapper.updateEntity(CustomerUpdateDTO, Customer) does not copy creditLimit on update.
 */
export interface CustomerUpdateRequest {
  customerName: string;
  customerType: CustomerType;
  phoneNumber: string;
  alternatePhoneNumber?: string;
  email?: string;
  address?: string;
  city?: string;
  state?: string;
  pincode?: string;
  gstNumber?: string;
  creditLimit?: number;
  notes?: string;
}

/** Matches CustomerAccountSummaryDTO (GET /api/v1/customers/{id}/account). */
export interface CustomerAccountSummary {
  customerId: number;
  customerCode: string;
  customerName: string;
  creditLimit: number | null;
  outstandingBalance: number | null;
  availableCredit: number | null;
}

// Read-only Sales Order types returned by GET /api/v1/sales/orders/customer/{customerId}
export type SalesOrderStatus = 'DRAFT' | 'CONFIRMED' | 'PROCESSING' | 'COMPLETED' | 'CANCELLED';
export type SalesPaymentStatus = 'UNPAID' | 'PARTIALLY_PAID' | 'PAID';

export interface CustomerSalesOrderItem {
  id: number;
  inventoryItemId: number;
  inventoryItemName: string;
  itemCode: string;
  quantity: number;
  unitPrice: number;
  discountAmount: number;
  taxAmount: number;
  lineTotal: number;
}

export interface CustomerSalesOrder {
  id: number;
  orderNumber: string;
  customerId: number;
  customerName: string;
  customerType: CustomerType;
  orderDate: string;
  deliveryDate: string | null;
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
  items: CustomerSalesOrderItem[];
}

export interface CustomerFormValues {
  customerName: string;
  customerType: CustomerType;
  phoneNumber: string;
  alternatePhoneNumber: string;
  email: string;
  address: string;
  city: string;
  state: string;
  pincode: string;
  gstNumber: string;
  creditLimit: string;
  notes: string;
}

export type CustomerFormErrors = Partial<Record<keyof CustomerFormValues, string>>;

const PHONE_REGEX = /^[0-9+\- ]{7,15}$/;
const PINCODE_REGEX = /^[1-9][0-9]{5}$/;
const GST_REGEX = /^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$/;
const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function createEmptyCustomerForm(): CustomerFormValues {
  return {
    customerName: '',
    customerType: 'WHOLESALE',
    phoneNumber: '',
    alternatePhoneNumber: '',
    email: '',
    address: '',
    city: '',
    state: '',
    pincode: '',
    gstNumber: '',
    creditLimit: '0',
    notes: '',
  };
}

export function customerToFormValues(customer: Customer): CustomerFormValues {
  return {
    customerName: customer.customerName ?? '',
    customerType: customer.customerType ?? 'WHOLESALE',
    phoneNumber: customer.phoneNumber ?? '',
    alternatePhoneNumber: customer.alternatePhoneNumber ?? '',
    email: customer.email ?? '',
    address: customer.address ?? '',
    city: customer.city ?? '',
    state: customer.state ?? '',
    pincode: customer.pincode ?? '',
    gstNumber: customer.gstNumber ?? '',
    creditLimit:
      customer.creditLimit !== null && customer.creditLimit !== undefined
        ? String(customer.creditLimit)
        : '0',
    notes: customer.notes ?? '',
  };
}

export function validateCustomerForm(
  values: CustomerFormValues,
  mode: 'create' | 'edit',
): CustomerFormErrors {
  const errors: CustomerFormErrors = {};

  const name = values.customerName.trim();
  if (!name) {
    errors.customerName = 'Customer name is required.';
  } else if (name.length < 2 || name.length > 100) {
    errors.customerName = 'Customer name must be between 2 and 100 characters.';
  }

  const phone = values.phoneNumber.trim();
  if (!phone) {
    errors.phoneNumber = 'Phone number is required.';
  } else if (!PHONE_REGEX.test(phone)) {
    errors.phoneNumber = 'Use 7–15 digits (optional +, -, or spaces).';
  }

  const altPhone = values.alternatePhoneNumber.trim();
  if (altPhone && !PHONE_REGEX.test(altPhone)) {
    errors.alternatePhoneNumber = 'Use 7–15 digits (optional +, -, or spaces).';
  }

  const email = values.email.trim();
  if (email) {
    if (email.length > 100) errors.email = 'Email must not exceed 100 characters.';
    else if (!EMAIL_REGEX.test(email)) errors.email = 'Enter a valid email address.';
  }

  if (values.address.trim().length > 200) {
    errors.address = 'Address must not exceed 200 characters.';
  }
  if (values.city.trim().length > 50) {
    errors.city = 'City must not exceed 50 characters.';
  }
  if (values.state.trim().length > 50) {
    errors.state = 'State must not exceed 50 characters.';
  }

  const pincode = values.pincode.trim();
  if (pincode && !PINCODE_REGEX.test(pincode)) {
    errors.pincode = 'Pincode must be a valid 6-digit Indian pincode.';
  }

  const gst = values.gstNumber.trim().toUpperCase();
  if (gst && !GST_REGEX.test(gst)) {
    errors.gstNumber = 'GST number must be a valid 15-character GSTIN (e.g. 29ABCDE1234F1Z5).';
  }

  if (mode === 'create' && values.creditLimit.trim() !== '') {
    const num = Number.parseFloat(values.creditLimit.trim());
    if (!Number.isFinite(num) || num < 0) {
      errors.creditLimit = 'Credit limit must be zero or greater.';
    }
  }

  if (values.notes.trim().length > 500) {
    errors.notes = 'Notes must not exceed 500 characters.';
  }

  return errors;
}

export function normalizeCustomerPayload(
  values: CustomerFormValues,
  mode: 'create' | 'edit',
): CustomerRequest | CustomerUpdateRequest {
  const payload: CustomerRequest = {
    customerName: values.customerName.trim(),
    customerType: values.customerType,
    phoneNumber: values.phoneNumber.trim(),
  };

  const altPhone = values.alternatePhoneNumber.trim();
  if (altPhone) payload.alternatePhoneNumber = altPhone;

  const email = values.email.trim();
  if (email) payload.email = email;

  const address = values.address.trim();
  if (address) payload.address = address;

  const city = values.city.trim();
  if (city) payload.city = city;

  const state = values.state.trim();
  if (state) payload.state = state;

  const pincode = values.pincode.trim();
  if (pincode) payload.pincode = pincode;

  // Omit empty gstNumber so backend unique-check on gstNumber doesn't collide on ""
  const gst = values.gstNumber.trim().toUpperCase();
  if (gst) payload.gstNumber = gst;

  const notes = values.notes.trim();
  if (notes) payload.notes = notes;

  if (mode === 'create' && values.creditLimit.trim() !== '') {
    const num = Number.parseFloat(values.creditLimit.trim());
    if (Number.isFinite(num) && num >= 0) {
      payload.creditLimit = Math.round((num + Number.EPSILON) * 100) / 100;
    }
  }

  return payload;
}

export function formatCustomerAddress(customer: Customer): string {
  const parts = [customer.address, customer.city, customer.state]
    .map((p) => p?.trim())
    .filter((p): p is string => Boolean(p));
  const base = parts.join(', ');
  if (customer.pincode?.trim()) {
    return base ? `${base} - ${customer.pincode.trim()}` : customer.pincode.trim();
  }
  return base || '—';
}
