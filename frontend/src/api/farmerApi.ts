import { API_ENDPOINTS } from '../config/env';
import type { ApiResponse } from '../types/api';
import type { Farmer, FarmerRequest } from '../types/farmer';
import { apiClient, authHttpClient } from './client';

export interface PublicFarmerRegistrationResult {
  farmerCode: string;
  message: string;
}

/**
 * POST /api/v1/public/farmers/register
 * Public self-registration endpoint: creates a Farmer record only (never a User login).
 */
export async function registerPublicFarmer(
  payload: FarmerRequest,
): Promise<PublicFarmerRegistrationResult> {
  const response = await authHttpClient.post<ApiResponse<PublicFarmerRegistrationResult>>(
    API_ENDPOINTS.farmers.publicRegister,
    payload,
    { headers: { 'Content-Type': 'application/json' } },
  );
  if (!response.data?.data?.farmerCode) {
    throw new Error('Registration confirmation did not include a farmer code.');
  }
  return response.data.data;
}

/** GET /api/v1/farmers */
export async function getAllFarmers(signal?: AbortSignal): Promise<Farmer[]> {
  const response = await apiClient.get<ApiResponse<Farmer[]>>(API_ENDPOINTS.farmers.base, {
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/farmers/active */
export async function getActiveFarmers(signal?: AbortSignal): Promise<Farmer[]> {
  const response = await apiClient.get<ApiResponse<Farmer[]>>(API_ENDPOINTS.farmers.active, {
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/farmers/{id} */
export async function getFarmerById(id: number | string, signal?: AbortSignal): Promise<Farmer> {
  const response = await apiClient.get<ApiResponse<Farmer>>(API_ENDPOINTS.farmers.byId(id), {
    signal,
  });
  if (!response.data?.data) {
    throw new Error('Farmer details response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/farmers/search?name={name} */
export async function searchFarmers(name: string, signal?: AbortSignal): Promise<Farmer[]> {
  const trimmed = name.trim();
  if (!trimmed) {
    return getAllFarmers(signal);
  }
  const response = await apiClient.get<ApiResponse<Farmer[]>>(API_ENDPOINTS.farmers.search, {
    params: { name: trimmed },
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** POST /api/v1/farmers (ADMIN, MANAGER, OPERATOR) */
export async function registerFarmer(payload: FarmerRequest): Promise<Farmer> {
  const response = await apiClient.post<ApiResponse<Farmer>>(
    API_ENDPOINTS.farmers.base,
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Register farmer response was empty.');
  }
  return response.data.data;
}

/** PUT /api/v1/farmers/{id} (ADMIN, MANAGER, OPERATOR) */
export async function updateFarmer(id: number | string, payload: FarmerRequest): Promise<Farmer> {
  const response = await apiClient.put<ApiResponse<Farmer>>(
    API_ENDPOINTS.farmers.byId(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Update farmer response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/farmers/{id}/deactivate (ADMIN, MANAGER, OPERATOR) */
export async function deactivateFarmer(id: number | string): Promise<Farmer> {
  const response = await apiClient.patch<ApiResponse<Farmer>>(
    API_ENDPOINTS.farmers.deactivate(id),
  );
  if (!response.data?.data) {
    throw new Error('Deactivate farmer response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/farmers/{id}/activate (ADMIN, MANAGER, OPERATOR) */
export async function activateFarmer(id: number | string): Promise<Farmer> {
  const response = await apiClient.patch<ApiResponse<Farmer>>(
    API_ENDPOINTS.farmers.activate(id),
  );
  if (!response.data?.data) {
    throw new Error('Reactivate farmer response was empty.');
  }
  return response.data.data;
}
