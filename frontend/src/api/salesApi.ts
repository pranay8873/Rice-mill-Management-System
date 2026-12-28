import { API_ENDPOINTS } from '../config/env';
import type { ApiResponse } from '../types/api';
import type {
  SalesOrder,
  SalesOrderRequest,
  SalesOrderStatus,
  SalesOrderSummary,
  SalesOrderUpdateRequest,
  SalesPaymentRequest,
  SalesPaymentStatus,
  SalesSummaryReport,
} from '../types/sales';
import { apiClient } from './client';

/** GET /api/v1/sales/orders */
export async function getAllSalesOrders(signal?: AbortSignal): Promise<SalesOrder[]> {
  const response = await apiClient.get<ApiResponse<SalesOrder[]>>(API_ENDPOINTS.sales.orders, {
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/sales/orders/{id} */
export async function getSalesOrderById(
  id: number | string,
  signal?: AbortSignal,
): Promise<SalesOrder> {
  const response = await apiClient.get<ApiResponse<SalesOrder>>(API_ENDPOINTS.sales.byId(id), {
    signal,
  });
  if (!response.data?.data) {
    throw new Error('Sales order details response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/sales/orders/number/{orderNumber} */
export async function getSalesOrderByNumber(
  orderNumber: string,
  signal?: AbortSignal,
): Promise<SalesOrder> {
  const response = await apiClient.get<ApiResponse<SalesOrder>>(
    API_ENDPOINTS.sales.byNumber(orderNumber.trim()),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Sales order lookup response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/sales/orders (ADMIN, MANAGER, OPERATOR) */
export async function createSalesOrder(payload: SalesOrderRequest): Promise<SalesOrder> {
  const response = await apiClient.post<ApiResponse<SalesOrder>>(
    API_ENDPOINTS.sales.orders,
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Create sales order response was empty.');
  }
  return response.data.data;
}

/** PUT /api/v1/sales/orders/{id} (ADMIN, MANAGER, OPERATOR; DRAFT only) */
export async function updateSalesOrder(
  id: number | string,
  payload: SalesOrderUpdateRequest,
): Promise<SalesOrder> {
  const response = await apiClient.put<ApiResponse<SalesOrder>>(
    API_ENDPOINTS.sales.byId(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Update sales order response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/sales/orders/{id}/confirm (ADMIN, MANAGER, OPERATOR) */
export async function confirmSalesOrder(id: number | string): Promise<SalesOrder> {
  const response = await apiClient.patch<ApiResponse<SalesOrder>>(API_ENDPOINTS.sales.confirm(id));
  if (!response.data?.data) {
    throw new Error('Confirm sales order response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/sales/orders/{id}/complete (ADMIN, MANAGER, OPERATOR) */
export async function completeSalesOrder(id: number | string): Promise<SalesOrder> {
  const response = await apiClient.patch<ApiResponse<SalesOrder>>(
    API_ENDPOINTS.sales.complete(id),
  );
  if (!response.data?.data) {
    throw new Error('Complete sales order response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/sales/orders/{id}/cancel (ADMIN, MANAGER, OPERATOR) */
export async function cancelSalesOrder(id: number | string): Promise<SalesOrder> {
  const response = await apiClient.patch<ApiResponse<SalesOrder>>(API_ENDPOINTS.sales.cancel(id));
  if (!response.data?.data) {
    throw new Error('Cancel sales order response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/sales/orders/{id}/payments (ADMIN, MANAGER, OPERATOR) */
export async function recordSalesPayment(
  id: number | string,
  payload: SalesPaymentRequest,
): Promise<SalesOrder> {
  const response = await apiClient.post<ApiResponse<SalesOrder>>(
    API_ENDPOINTS.sales.payments(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Record payment response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/sales/orders/customer/{customerId} */
export async function getSalesOrdersByCustomer(
  customerId: number | string,
  signal?: AbortSignal,
): Promise<SalesOrder[]> {
  const response = await apiClient.get<ApiResponse<SalesOrder[]>>(
    API_ENDPOINTS.sales.byCustomer(customerId),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/sales/orders/status/{status} */
export async function getSalesOrdersByStatus(
  status: SalesOrderStatus,
  signal?: AbortSignal,
): Promise<SalesOrder[]> {
  const response = await apiClient.get<ApiResponse<SalesOrder[]>>(
    API_ENDPOINTS.sales.byStatus(status),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/sales/orders/payment-status/{status} */
export async function getSalesOrdersByPaymentStatus(
  status: SalesPaymentStatus,
  signal?: AbortSignal,
): Promise<SalesOrder[]> {
  const response = await apiClient.get<ApiResponse<SalesOrder[]>>(
    API_ENDPOINTS.sales.byPaymentStatus(status),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/sales/orders/date-range?startDate=...&endDate=... */
export async function getSalesOrdersByDateRange(
  startDate: string,
  endDate: string,
  signal?: AbortSignal,
): Promise<SalesOrder[]> {
  const response = await apiClient.get<ApiResponse<SalesOrder[]>>(API_ENDPOINTS.sales.dateRange, {
    params: { startDate, endDate },
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/sales/orders/search?keyword=... */
export async function searchSalesOrders(
  keyword: string,
  signal?: AbortSignal,
): Promise<SalesOrder[]> {
  const response = await apiClient.get<ApiResponse<SalesOrder[]>>(API_ENDPOINTS.sales.search, {
    params: { keyword: keyword.trim() },
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/sales/orders/{id}/summary */
export async function getSalesOrderSummary(
  id: number | string,
  signal?: AbortSignal,
): Promise<SalesOrderSummary> {
  const response = await apiClient.get<ApiResponse<SalesOrderSummary>>(
    API_ENDPOINTS.sales.summary(id),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Sales order summary response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/reports/sales/summary */
export async function getSalesSummaryReport(signal?: AbortSignal): Promise<SalesSummaryReport> {
  const response = await apiClient.get<ApiResponse<SalesSummaryReport>>(
    API_ENDPOINTS.reports.salesSummary,
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Sales summary report response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/reports/sales/summary-by-date?startDate=...&endDate=... */
export async function getSalesSummaryByDate(
  startDate: string,
  endDate: string,
  signal?: AbortSignal,
): Promise<SalesSummaryReport> {
  const response = await apiClient.get<ApiResponse<SalesSummaryReport>>(
    API_ENDPOINTS.reports.salesSummaryByDate,
    { params: { startDate, endDate }, signal },
  );
  if (!response.data?.data) {
    throw new Error('Sales summary by date response was empty.');
  }
  return response.data.data;
}
