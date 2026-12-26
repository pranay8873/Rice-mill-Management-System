import { API_ENDPOINTS } from '../config/env';
import { setAccessToken } from '../lib/tokenStore';
import type { ApiResponse } from '../types/api';
import type { Farmer } from '../types/farmer';
import { apiClient, authHttpClient } from './client';

export interface OtpRequestResponse {
  message: string;
  cooldownSeconds: number;
  expiresInSeconds: number;
}

export interface FarmerProcurementSummary {
  farmerId: number;
  farmerName: string;
  totalProcurementCount: number;
  totalNetWeight: number | null;
  totalProcurementAmount: number | null;
  totalPaidAmount: number | null;
  totalBalanceAmount: number | null;
}

export interface FarmerMillingSummary {
  farmerId: number;
  farmerName: string;
  totalBatchCount: number;
  totalInputPaddyWeight: number | null;
  totalOutputWeight: number | null;
  totalMillingCharge: number | null;
  totalPaidAmount: number | null;
  totalBalanceAmount: number | null;
}

export interface FarmerPortalOverview {
  procurementSummary: FarmerProcurementSummary | null;
  millingSummary: FarmerMillingSummary | null;
  unsupportedMetrics: string[];
}

export interface FarmerProcurementRecord {
  id: number;
  procurementCode: string;
  procurementDate: string;
  paddyVariety: string;
  grossWeight: number | null;
  tareWeight: number | null;
  netWeight: number | null;
  pricePerKg: number | null;
  totalAmount: number | null;
  paidAmount: number | null;
  balanceAmount: number | null;
  paymentStatus: string | null;
  vehicleNumber: string | null;
  notes: string | null;
}

export interface FarmerMillingRecord {
  id: number;
  batchCode: string;
  millingType: string;
  millingDate: string;
  paddyVariety: string;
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

export interface FarmerPaymentSummaryItem {
  referenceCode: string;
  sourceType: 'PROCUREMENT' | 'MILLING';
  date: string;
  totalAmount: number | null;
  paidAmount: number | null;
  balanceAmount: number | null;
  paymentStatus: string;
}

/** POST /api/v1/auth/farmer/request-otp */
export async function requestFarmerOtp(phoneNumber: string): Promise<OtpRequestResponse> {
  const response = await authHttpClient.post<ApiResponse<OtpRequestResponse>>(
    API_ENDPOINTS.farmerAuth.requestOtp,
    { phoneNumber: phoneNumber.trim() },
    { headers: { 'Content-Type': 'application/json' } },
  );
  return response.data.data;
}

/** POST /api/v1/auth/farmer/verify-otp */
export async function verifyFarmerOtp(phoneNumber: string, otp: string): Promise<string> {
  const response = await authHttpClient.post<ApiResponse<string>>(
    API_ENDPOINTS.farmerAuth.verifyOtp,
    { phoneNumber: phoneNumber.trim(), otp: otp.trim() },
    { headers: { 'Content-Type': 'application/json' } },
  );
  const token = response.data?.data;
  if (!token || typeof token !== 'string') {
    throw new Error('OTP verification response did not include an access token.');
  }
  setAccessToken(token);
  return token;
}

export async function getFarmerPortalProfile(signal?: AbortSignal): Promise<Farmer> {
  const response = await apiClient.get<ApiResponse<Farmer>>(API_ENDPOINTS.farmerPortal.profile, {
    signal,
  });
  return response.data.data;
}

export async function getFarmerPortalOverview(signal?: AbortSignal): Promise<FarmerPortalOverview> {
  const response = await apiClient.get<ApiResponse<FarmerPortalOverview>>(
    API_ENDPOINTS.farmerPortal.overview,
    { signal },
  );
  return response.data.data;
}

export async function getFarmerPortalProcurements(
  signal?: AbortSignal,
): Promise<FarmerProcurementRecord[]> {
  const response = await apiClient.get<ApiResponse<FarmerProcurementRecord[]>>(
    API_ENDPOINTS.farmerPortal.procurements,
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

export async function getFarmerPortalMillingBatches(
  signal?: AbortSignal,
): Promise<FarmerMillingRecord[]> {
  const response = await apiClient.get<ApiResponse<FarmerMillingRecord[]>>(
    API_ENDPOINTS.farmerPortal.millingBatches,
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

export async function getFarmerPortalPayments(
  signal?: AbortSignal,
): Promise<FarmerPaymentSummaryItem[]> {
  const response = await apiClient.get<ApiResponse<FarmerPaymentSummaryItem[]>>(
    API_ENDPOINTS.farmerPortal.payments,
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}
