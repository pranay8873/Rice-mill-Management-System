import { API_ENDPOINTS } from '../config/env';
import type { ApiResponse } from '../types/api';
import type {
  InventoryCategory,
  InventoryItem,
  InventoryItemRequest,
  InventorySummary,
  InventoryTransaction,
  StockAdjustmentRequest,
  StockOperationRequest,
  StockUpdateResult,
} from '../types/inventory';
import { apiClient } from './client';

/** GET /api/v1/inventory/items — returns active inventory items. */
export async function getAllInventoryItems(signal?: AbortSignal): Promise<InventoryItem[]> {
  const response = await apiClient.get<ApiResponse<InventoryItem[]>>(API_ENDPOINTS.inventory.items, {
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/inventory/items/{id} */
export async function getInventoryItemById(
  id: number | string,
  signal?: AbortSignal,
): Promise<InventoryItem> {
  const response = await apiClient.get<ApiResponse<InventoryItem>>(
    API_ENDPOINTS.inventory.byId(id),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Inventory item details response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/inventory/items/{id}/stock */
export async function getInventoryItemStock(
  id: number | string,
  signal?: AbortSignal,
): Promise<InventoryItem> {
  const response = await apiClient.get<ApiResponse<InventoryItem>>(
    API_ENDPOINTS.inventory.stock(id),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Current stock response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/inventory/items (ADMIN, MANAGER) */
export async function createInventoryItem(payload: InventoryItemRequest): Promise<InventoryItem> {
  const response = await apiClient.post<ApiResponse<InventoryItem>>(
    API_ENDPOINTS.inventory.items,
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Create inventory item response was empty.');
  }
  return response.data.data;
}

/** PUT /api/v1/inventory/items/{id} (ADMIN, MANAGER) */
export async function updateInventoryItem(
  id: number | string,
  payload: InventoryItemRequest,
): Promise<InventoryItem> {
  const response = await apiClient.put<ApiResponse<InventoryItem>>(
    API_ENDPOINTS.inventory.byId(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Update inventory item response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/inventory/items/{id}/deactivate (ADMIN, MANAGER) */
export async function deactivateInventoryItem(id: number | string): Promise<InventoryItem> {
  const response = await apiClient.patch<ApiResponse<InventoryItem>>(
    API_ENDPOINTS.inventory.deactivate(id),
  );
  if (!response.data?.data) {
    throw new Error('Deactivate inventory item response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/inventory/items/{id}/stock-in (ADMIN, MANAGER) */
export async function addInventoryStock(
  id: number | string,
  payload: StockOperationRequest,
): Promise<StockUpdateResult> {
  const response = await apiClient.post<ApiResponse<StockUpdateResult>>(
    API_ENDPOINTS.inventory.stockIn(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Stock-in response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/inventory/items/{id}/stock-out (ADMIN, MANAGER) */
export async function reduceInventoryStock(
  id: number | string,
  payload: StockOperationRequest,
): Promise<StockUpdateResult> {
  const response = await apiClient.post<ApiResponse<StockUpdateResult>>(
    API_ENDPOINTS.inventory.stockOut(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Stock-out response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/inventory/items/{id}/adjust (ADMIN, MANAGER) */
export async function adjustInventoryStock(
  id: number | string,
  payload: StockAdjustmentRequest,
): Promise<StockUpdateResult> {
  const response = await apiClient.post<ApiResponse<StockUpdateResult>>(
    API_ENDPOINTS.inventory.adjust(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Stock adjustment response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/inventory/items/low-stock */
export async function getLowStockItems(signal?: AbortSignal): Promise<InventoryItem[]> {
  const response = await apiClient.get<ApiResponse<InventoryItem[]>>(
    API_ENDPOINTS.inventory.lowStock,
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/inventory/items/search?name=... */
export async function searchInventoryItemsByName(
  name: string,
  signal?: AbortSignal,
): Promise<InventoryItem[]> {
  const trimmed = name.trim();
  if (!trimmed) {
    return getAllInventoryItems(signal);
  }
  const response = await apiClient.get<ApiResponse<InventoryItem[]>>(
    API_ENDPOINTS.inventory.search,
    { params: { name: trimmed }, signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/inventory/items/category/{category} */
export async function getInventoryItemsByCategory(
  category: InventoryCategory,
  signal?: AbortSignal,
): Promise<InventoryItem[]> {
  const response = await apiClient.get<ApiResponse<InventoryItem[]>>(
    API_ENDPOINTS.inventory.byCategory(category),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/inventory/items/{id}/transactions */
export async function getInventoryItemTransactions(
  id: number | string,
  signal?: AbortSignal,
): Promise<InventoryTransaction[]> {
  const response = await apiClient.get<ApiResponse<InventoryTransaction[]>>(
    API_ENDPOINTS.inventory.transactions(id),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/reports/inventory/summary */
export async function getInventorySummaryReport(signal?: AbortSignal): Promise<InventorySummary> {
  const response = await apiClient.get<ApiResponse<InventorySummary>>(
    API_ENDPOINTS.reports.inventorySummary,
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Inventory summary report response was empty.');
  }
  return response.data.data;
}

/**
 * Aggregates transaction history across the supplied active items using the existing
 * per-item GET /api/v1/inventory/items/{id}/transactions endpoint.
 * (No global transactions endpoint exists on the backend yet.)
 */
export async function getTransactionsAcrossItems(
  items: InventoryItem[],
  signal?: AbortSignal,
): Promise<{ transactions: InventoryTransaction[]; failedItemCount: number }> {
  if (items.length === 0) {
    return { transactions: [], failedItemCount: 0 };
  }

  const results: InventoryTransaction[] = [];
  let failedItemCount = 0;
  const concurrency = 6;

  for (let i = 0; i < items.length; i += concurrency) {
    if (signal?.aborted) break;
    const batch = items.slice(i, i + concurrency);
    const settled = await Promise.allSettled(
      batch.map((item) => getInventoryItemTransactions(item.id, signal)),
    );
    for (const res of settled) {
      if (res.status === 'fulfilled') {
        results.push(...res.value);
      } else {
        failedItemCount += 1;
      }
    }
  }

  results.sort((a, b) => {
    const dateDiff = b.transactionDate.localeCompare(a.transactionDate);
    return dateDiff !== 0 ? dateDiff : b.id - a.id;
  });

  return { transactions: results, failedItemCount };
}
