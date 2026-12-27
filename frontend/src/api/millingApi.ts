import { API_ENDPOINTS } from '../config/env';
import type { ApiResponse } from '../types/api';
import {
  MILLING_OUTPUT_CATEGORIES,
  type FarmerMillingSummary,
  type InventoryItemSnapshot,
  type MillingBatch,
  type MillingBatchInventoryResult,
  type MillingBatchRequest,
  type MillingOutputCategory,
} from '../types/milling';
import { apiClient } from './client';

/** GET /api/v1/milling-batches */
export async function getAllMillingBatches(signal?: AbortSignal): Promise<MillingBatch[]> {
  const response = await apiClient.get<ApiResponse<MillingBatch[]>>(API_ENDPOINTS.milling.base, {
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/milling-batches/{id} */
export async function getMillingBatchById(
  id: number | string,
  signal?: AbortSignal,
): Promise<MillingBatch> {
  const response = await apiClient.get<ApiResponse<MillingBatch>>(
    API_ENDPOINTS.milling.byId(id),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Milling batch details response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/milling-batches (ADMIN, MANAGER, OPERATOR) */
export async function createMillingBatch(payload: MillingBatchRequest): Promise<MillingBatch> {
  const response = await apiClient.post<ApiResponse<MillingBatch>>(
    API_ENDPOINTS.milling.base,
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Create milling batch response was empty.');
  }
  return response.data.data;
}

/** PUT /api/v1/milling-batches/{id} (ADMIN, MANAGER, OPERATOR) */
export async function updateMillingBatch(
  id: number | string,
  payload: MillingBatchRequest,
): Promise<MillingBatch> {
  const response = await apiClient.put<ApiResponse<MillingBatch>>(
    API_ENDPOINTS.milling.byId(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Update milling batch response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/milling-batches/{id}/deactivate (ADMIN, MANAGER, OPERATOR) */
export async function deactivateMillingBatch(id: number | string): Promise<MillingBatch> {
  const response = await apiClient.patch<ApiResponse<MillingBatch>>(
    API_ENDPOINTS.milling.deactivate(id),
  );
  if (!response.data?.data) {
    throw new Error('Deactivate milling batch response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/milling-batches/farmer/{farmerId} */
export async function getMillingBatchesByFarmer(
  farmerId: number | string,
  signal?: AbortSignal,
): Promise<MillingBatch[]> {
  const response = await apiClient.get<ApiResponse<MillingBatch[]>>(
    API_ENDPOINTS.milling.byFarmer(farmerId),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/milling-batches/procurement/{procurementId} */
export async function getMillingBatchesByProcurement(
  procurementId: number | string,
  signal?: AbortSignal,
): Promise<MillingBatch[]> {
  const response = await apiClient.get<ApiResponse<MillingBatch[]>>(
    API_ENDPOINTS.milling.byProcurement(procurementId),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/milling-batches/date-range?startDate=...&endDate=... */
export async function getMillingBatchesByDateRange(
  startDate: string,
  endDate: string,
  signal?: AbortSignal,
): Promise<MillingBatch[]> {
  const response = await apiClient.get<ApiResponse<MillingBatch[]>>(
    API_ENDPOINTS.milling.dateRange,
    { params: { startDate, endDate }, signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/milling-batches/search?farmerName=... */
export async function searchMillingBatchesByFarmer(
  farmerName: string,
  signal?: AbortSignal,
): Promise<MillingBatch[]> {
  const trimmed = farmerName.trim();
  if (!trimmed) {
    return getAllMillingBatches(signal);
  }
  const response = await apiClient.get<ApiResponse<MillingBatch[]>>(
    API_ENDPOINTS.milling.search,
    { params: { farmerName: trimmed }, signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/milling-batches/farmer/{farmerId}/summary */
export async function getFarmerMillingSummary(
  farmerId: number | string,
  signal?: AbortSignal,
): Promise<FarmerMillingSummary> {
  const response = await apiClient.get<ApiResponse<FarmerMillingSummary>>(
    API_ENDPOINTS.milling.farmerSummary(farmerId),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Farmer milling summary response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/inventory/milling-batches/{id}/post (ADMIN, MANAGER, OPERATOR, idempotent) */
export async function postMillingBatchOutput(
  millingBatchId: number | string,
): Promise<MillingBatchInventoryResult> {
  const response = await apiClient.post<ApiResponse<MillingBatchInventoryResult>>(
    API_ENDPOINTS.milling.postToInventory(millingBatchId),
  );
  if (!response.data?.data) {
    throw new Error('Post milling batch output response was empty.');
  }
  return response.data.data;
}

/**
 * Read-only lookup of active inventory items mapped to milling output categories.
 * Returns the first active item per output category (matching MillingInventoryServiceImpl).
 */
export async function getMillingOutputInventoryMap(
  signal?: AbortSignal,
): Promise<Partial<Record<MillingOutputCategory, InventoryItemSnapshot>>> {
  const response = await apiClient.get<ApiResponse<InventoryItemSnapshot[]>>(
    API_ENDPOINTS.inventoryItemsReadOnly,
    { signal },
  );
  const items = Array.isArray(response.data?.data) ? response.data.data : [];
  const map: Partial<Record<MillingOutputCategory, InventoryItemSnapshot>> = {};
  for (const cat of MILLING_OUTPUT_CATEGORIES) {
    const match = items.find((item) => item.category === cat && item.active !== false);
    if (match) {
      map[cat] = match;
    }
  }
  return map;
}
