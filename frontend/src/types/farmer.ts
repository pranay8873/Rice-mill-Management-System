/**
 * Matches com.ricemill.management.farmer.dto.response.FarmerResponseDTO
 */
export interface Farmer {
  id: number;
  farmerCode: string;
  fullName: string;
  phoneNumber: string;
  alternatePhoneNumber: string | null;
  village: string | null;
  mandal: string | null;
  district: string | null;
  state: string | null;
  pinCode: string | null;
  createdAt: string;
  updatedAt: string;
  active: boolean;
}

/**
 * Matches com.ricemill.management.farmer.dto.request.FarmerRequestDTO
 * Server-owned fields (id, farmerCode, timestamps, active) are intentionally omitted.
 * Blank optional fields are sent as empty string ("") so ModelMapper + trimToNull
 * cleanly clears existing values on PUT updates.
 */
export interface FarmerRequest {
  fullName: string;
  phoneNumber: string;
  alternatePhoneNumber: string;
  village: string;
  mandal: string;
  district: string;
  state: string;
  pinCode: string;
}

export type FarmerFormErrors = Partial<Record<keyof FarmerRequest, string>>;

export const INDIAN_MOBILE_REGEX = /^[6-9]\d{9}$/;
export const INDIAN_PIN_REGEX = /^[1-9]\d{5}$/;

export function createEmptyFarmerForm(): FarmerRequest {
  return {
    fullName: '',
    phoneNumber: '',
    alternatePhoneNumber: '',
    village: '',
    mandal: '',
    district: '',
    state: '',
    pinCode: '',
  };
}

export function farmerToFormValues(farmer: Farmer): FarmerRequest {
  return {
    fullName: farmer.fullName ?? '',
    phoneNumber: farmer.phoneNumber ?? '',
    alternatePhoneNumber: farmer.alternatePhoneNumber ?? '',
    village: farmer.village ?? '',
    mandal: farmer.mandal ?? '',
    district: farmer.district ?? '',
    state: farmer.state ?? '',
    pinCode: farmer.pinCode ?? '',
  };
}

export function normalizeFarmerPayload(values: FarmerRequest): FarmerRequest {
  return {
    fullName: values.fullName.trim(),
    phoneNumber: values.phoneNumber.trim(),
    alternatePhoneNumber: values.alternatePhoneNumber.trim(),
    village: values.village.trim(),
    mandal: values.mandal.trim(),
    district: values.district.trim(),
    state: values.state.trim(),
    pinCode: values.pinCode.trim(),
  };
}

export function validateFarmerForm(values: FarmerRequest): FarmerFormErrors {
  const errors: FarmerFormErrors = {};
  const payload = normalizeFarmerPayload(values);

  if (!payload.fullName) {
    errors.fullName = 'Full name is required.';
  } else if (payload.fullName.length < 2 || payload.fullName.length > 100) {
    errors.fullName = 'Full name must be between 2 and 100 characters.';
  }

  if (!payload.phoneNumber) {
    errors.phoneNumber = 'Primary phone number is required.';
  } else if (!INDIAN_MOBILE_REGEX.test(payload.phoneNumber)) {
    errors.phoneNumber = 'Enter a valid 10-digit Indian mobile number starting with 6–9.';
  }

  if (payload.alternatePhoneNumber && !INDIAN_MOBILE_REGEX.test(payload.alternatePhoneNumber)) {
    errors.alternatePhoneNumber = 'Enter a valid 10-digit Indian mobile number starting with 6–9.';
  } else if (
    payload.alternatePhoneNumber &&
    payload.alternatePhoneNumber === payload.phoneNumber
  ) {
    errors.alternatePhoneNumber = 'Alternate phone number should differ from the primary number.';
  }

  if (payload.village.length > 100) {
    errors.village = 'Village must not exceed 100 characters.';
  }
  if (payload.mandal.length > 100) {
    errors.mandal = 'Mandal must not exceed 100 characters.';
  }
  if (payload.district.length > 100) {
    errors.district = 'District must not exceed 100 characters.';
  }
  if (payload.state.length > 100) {
    errors.state = 'State must not exceed 100 characters.';
  }

  if (payload.pinCode && !INDIAN_PIN_REGEX.test(payload.pinCode)) {
    errors.pinCode = 'Enter a valid 6-digit PIN code (cannot start with 0).';
  }

  return errors;
}

export function formatFarmerAddress(farmer: Farmer): string {
  const parts = [farmer.village, farmer.mandal, farmer.district, farmer.state]
    .map((part) => part?.trim())
    .filter(Boolean);

  let address = parts.join(', ');
  if (farmer.pinCode?.trim()) {
    address = address ? `${address} - ${farmer.pinCode.trim()}` : farmer.pinCode.trim();
  }
  return address;
}
