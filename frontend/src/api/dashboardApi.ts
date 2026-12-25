import { API_ENDPOINTS } from '../config/env';
import type { ApiResponse } from '../types/api';
import type {
  DashboardAccountingDTO,
  DashboardDateParams,
  DashboardInventoryDTO,
  DashboardMillingDTO,
  DashboardOverviewDTO,
  DashboardProcurementDTO,
  DashboardRecentActivityDTO,
  DashboardSalesDTO,
} from '../types/dashboard';
import { apiClient } from './client';

function cleanDateParams(params?: DashboardDateParams): Record<string, string> | undefined {
  if (!params) return undefined;
  const cleaned: Record<string, string> = {};
  if (params.startDate && params.startDate.trim()) {
    cleaned.startDate = params.startDate.trim();
  }
  if (params.endDate && params.endDate.trim()) {
    cleaned.endDate = params.endDate.trim();
  }
  return Object.keys(cleaned).length > 0 ? cleaned : undefined;
}

export async function getDashboardOverview(
  params?: DashboardDateParams,
  signal?: AbortSignal,
): Promise<DashboardOverviewDTO> {
  const response = await apiClient.get<ApiResponse<DashboardOverviewDTO>>(
    API_ENDPOINTS.dashboard.overview,
    { params: cleanDateParams(params), signal },
  );
  return response.data.data;
}

export async function getDashboardProcurement(
  params?: DashboardDateParams,
  signal?: AbortSignal,
): Promise<DashboardProcurementDTO> {
  const response = await apiClient.get<ApiResponse<DashboardProcurementDTO>>(
    API_ENDPOINTS.dashboard.procurement,
    { params: cleanDateParams(params), signal },
  );
  return response.data.data;
}

export async function getDashboardMilling(
  params?: DashboardDateParams,
  signal?: AbortSignal,
): Promise<DashboardMillingDTO> {
  const response = await apiClient.get<ApiResponse<DashboardMillingDTO>>(
    API_ENDPOINTS.dashboard.milling,
    { params: cleanDateParams(params), signal },
  );
  return response.data.data;
}

export async function getDashboardInventory(
  params?: DashboardDateParams,
  signal?: AbortSignal,
): Promise<DashboardInventoryDTO> {
  const response = await apiClient.get<ApiResponse<DashboardInventoryDTO>>(
    API_ENDPOINTS.dashboard.inventory,
    { params: cleanDateParams(params), signal },
  );
  return response.data.data;
}

export async function getDashboardSales(
  params?: DashboardDateParams,
  signal?: AbortSignal,
): Promise<DashboardSalesDTO> {
  const response = await apiClient.get<ApiResponse<DashboardSalesDTO>>(
    API_ENDPOINTS.dashboard.sales,
    { params: cleanDateParams(params), signal },
  );
  return response.data.data;
}

/**
 * Restricted to ADMIN, MANAGER, and ACCOUNTANT roles on the backend.
 */
export async function getDashboardAccounting(
  params?: DashboardDateParams,
  signal?: AbortSignal,
): Promise<DashboardAccountingDTO> {
  const response = await apiClient.get<ApiResponse<DashboardAccountingDTO>>(
    API_ENDPOINTS.dashboard.accounting,
    { params: cleanDateParams(params), signal },
  );
  return response.data.data;
}

export async function getDashboardRecentActivities(
  params?: DashboardDateParams,
  signal?: AbortSignal,
): Promise<DashboardRecentActivityDTO[]> {
  const response = await apiClient.get<ApiResponse<DashboardRecentActivityDTO[]>>(
    API_ENDPOINTS.dashboard.recentActivities,
    { params: cleanDateParams(params), signal },
  );
  return Array.isArray(response.data.data) ? response.data.data : [];
}
