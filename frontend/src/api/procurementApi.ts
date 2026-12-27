import { API_ENDPOINTS } from '../config/env';
import type { ApiResponse } from '../types/api';
import type {
  FarmerProcurementSummary,
  Procurement,
  ProcurementRequest,
} from '../types/procurement';
import { apiClient } from './client';

/** GET /api/v1/procurements */
export async function getAllProcurements(signal?: AbortSignal): Promise<Procurement[]> {
  const response = await apiClient.get<ApiResponse<Procurement[]>>(
    API_ENDPOINTS.procurements.base,
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/procurements/{id} */
export async function getProcurementById(
  id: number | string,
  signal?: AbortSignal,
): Promise<Procurement> {
  const response = await apiClient.get<ApiResponse<Procurement>>(
    API_ENDPOINTS.procurements.byId(id),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Procurement details response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/procurements (ADMIN, MANAGER, OPERATOR) */
export async function createProcurement(payload: ProcurementRequest): Promise<Procurement> {
  const response = await apiClient.post<ApiResponse<Procurement>>(
    API_ENDPOINTS.procurements.base,
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Create procurement response was empty.');
  }
  return response.data.data;
}

/** PUT /api/v1/procurements/{id} (ADMIN, MANAGER, OPERATOR) */
export async function updateProcurement(
  id: number | string,
  payload: ProcurementRequest,
): Promise<Procurement> {
  const response = await apiClient.put<ApiResponse<Procurement>>(
    API_ENDPOINTS.procurements.byId(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Update procurement response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/procurements/{id}/deactivate (ADMIN, MANAGER, OPERATOR) */
export async function deactivateProcurement(id: number | string): Promise<Procurement> {
  const response = await apiClient.patch<ApiResponse<Procurement>>(
    API_ENDPOINTS.procurements.deactivate(id),
  );
  if (!response.data?.data) {
    throw new Error('Deactivate procurement response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/procurements/farmer/{farmerId} */
export async function getProcurementsByFarmer(
  farmerId: number | string,
  signal?: AbortSignal,
): Promise<Procurement[]> {
  const response = await apiClient.get<ApiResponse<Procurement[]>>(
    API_ENDPOINTS.procurements.byFarmer(farmerId),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/procurements/farmer/{farmerId}/summary */
export async function getFarmerProcurementSummary(
  farmerId: number | string,
  signal?: AbortSignal,
): Promise<FarmerProcurementSummary> {
  const response = await apiClient.get<ApiResponse<FarmerProcurementSummary>>(
    API_ENDPOINTS.procurements.farmerSummary(farmerId),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Farmer procurement summary response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/procurements/date-range?startDate=...&endDate=... */
export async function getProcurementsByDateRange(
  startDate: string,
  endDate: string,
  signal?: AbortSignal,
): Promise<Procurement[]> {
  const response = await apiClient.get<ApiResponse<Procurement[]>>(
    API_ENDPOINTS.procurements.dateRange,
    { params: { startDate, endDate }, signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/procurements/search?farmerName=... */
export async function searchProcurementsByFarmer(
  farmerName: string,
  signal?: AbortSignal,
): Promise<Procurement[]> {
  const trimmed = farmerName.trim();
  if (!trimmed) {
    return getAllProcurements(signal);
  }
  const response = await apiClient.get<ApiResponse<Procurement[]>>(
    API_ENDPOINTS.procurements.search,
    { params: { farmerName: trimmed }, signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}
