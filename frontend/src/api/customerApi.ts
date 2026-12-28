import { API_ENDPOINTS } from '../config/env';
import type { ApiResponse } from '../types/api';
import type {
  Customer,
  CustomerAccountSummary,
  CustomerRequest,
  CustomerSalesOrder,
  CustomerType,
  CustomerUpdateRequest,
} from '../types/customer';
import { apiClient } from './client';

/** GET /api/v1/customers — returns active customers only. */
export async function getActiveCustomers(signal?: AbortSignal): Promise<Customer[]> {
  const response = await apiClient.get<ApiResponse<Customer[]>>(API_ENDPOINTS.customers.base, {
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/customers/{id} — returns customer even if deactivated. */
export async function getCustomerById(
  id: number | string,
  signal?: AbortSignal,
): Promise<Customer> {
  const response = await apiClient.get<ApiResponse<Customer>>(API_ENDPOINTS.customers.byId(id), {
    signal,
  });
  if (!response.data?.data) {
    throw new Error('Customer details response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/customers/code/{customerCode} */
export async function getCustomerByCode(
  code: string,
  signal?: AbortSignal,
): Promise<Customer> {
  const response = await apiClient.get<ApiResponse<Customer>>(
    API_ENDPOINTS.customers.byCode(code.trim()),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Customer lookup response was empty.');
  }
  return response.data.data;
}

/** POST /api/v1/customers (ADMIN, MANAGER, OPERATOR) */
export async function createCustomer(payload: CustomerRequest): Promise<Customer> {
  const response = await apiClient.post<ApiResponse<Customer>>(
    API_ENDPOINTS.customers.base,
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Create customer response was empty.');
  }
  return response.data.data;
}

/** PUT /api/v1/customers/{id} (ADMIN, MANAGER, OPERATOR) */
export async function updateCustomer(
  id: number | string,
  payload: CustomerUpdateRequest,
): Promise<Customer> {
  const response = await apiClient.put<ApiResponse<Customer>>(
    API_ENDPOINTS.customers.byId(id),
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Update customer response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/customers/{id}/deactivate (ADMIN, MANAGER, OPERATOR) */
export async function deactivateCustomer(id: number | string): Promise<Customer> {
  const response = await apiClient.patch<ApiResponse<Customer>>(
    API_ENDPOINTS.customers.deactivate(id),
  );
  if (!response.data?.data) {
    throw new Error('Deactivate customer response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/customers/search?name=... (includes inactive customers). */
export async function searchCustomersByName(
  name: string,
  signal?: AbortSignal,
): Promise<Customer[]> {
  const trimmed = name.trim();
  if (!trimmed) return getActiveCustomers(signal);
  const response = await apiClient.get<ApiResponse<Customer[]>>(API_ENDPOINTS.customers.search, {
    params: { name: trimmed },
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/customers/search/phone?phoneNumber=... (exact match; includes inactive). */
export async function searchCustomerByPhone(
  phoneNumber: string,
  signal?: AbortSignal,
): Promise<Customer> {
  const response = await apiClient.get<ApiResponse<Customer>>(
    API_ENDPOINTS.customers.searchPhone,
    { params: { phoneNumber: phoneNumber.trim() }, signal },
  );
  if (!response.data?.data) {
    throw new Error('Customer phone lookup response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/customers/type/{customerType} (includes inactive customers). */
export async function getCustomersByType(
  customerType: CustomerType,
  signal?: AbortSignal,
): Promise<Customer[]> {
  const response = await apiClient.get<ApiResponse<Customer[]>>(
    API_ENDPOINTS.customers.byType(customerType),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/customers/city/{city} (includes inactive customers). */
export async function getCustomersByCity(
  city: string,
  signal?: AbortSignal,
): Promise<Customer[]> {
  const response = await apiClient.get<ApiResponse<Customer[]>>(
    API_ENDPOINTS.customers.byCity(city.trim()),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** GET /api/v1/customers/{id}/account */
export async function getCustomerAccountSummary(
  id: number | string,
  signal?: AbortSignal,
): Promise<CustomerAccountSummary> {
  const response = await apiClient.get<ApiResponse<CustomerAccountSummary>>(
    API_ENDPOINTS.customers.account(id),
    { signal },
  );
  if (!response.data?.data) {
    throw new Error('Customer account summary response was empty.');
  }
  return response.data.data;
}

/** GET /api/v1/sales/orders/customer/{customerId} */
export async function getCustomerSalesOrders(
  customerId: number | string,
  signal?: AbortSignal,
): Promise<CustomerSalesOrder[]> {
  const response = await apiClient.get<ApiResponse<CustomerSalesOrder[]>>(
    API_ENDPOINTS.salesOrdersByCustomer(customerId),
    { signal },
  );
  return Array.isArray(response.data?.data) ? response.data.data : [];
}
