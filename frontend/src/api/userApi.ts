import { API_ENDPOINTS } from '../config/env';
import type { ApiResponse } from '../types/api';
import type { CreateStaffPayload, StaffRole, UserProfile } from '../types/auth';
import { apiClient } from './client';

/** GET /api/v1/users (ADMIN only) */
export async function getAllUsers(signal?: AbortSignal): Promise<UserProfile[]> {
  const response = await apiClient.get<ApiResponse<UserProfile[]>>(API_ENDPOINTS.users.base, {
    signal,
  });
  return Array.isArray(response.data?.data) ? response.data.data : [];
}

/** POST /api/v1/users (ADMIN only — MANAGER, ACCOUNTANT, OPERATOR only) */
export async function createStaffUser(payload: CreateStaffPayload): Promise<UserProfile> {
  const response = await apiClient.post<ApiResponse<UserProfile>>(
    API_ENDPOINTS.users.base,
    payload,
  );
  if (!response.data?.data) {
    throw new Error('Create staff response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/users/{id}/deactivate (ADMIN only) */
export async function deactivateUserAccount(id: number): Promise<UserProfile> {
  const response = await apiClient.patch<ApiResponse<UserProfile>>(
    API_ENDPOINTS.users.deactivate(id),
  );
  if (!response.data?.data) {
    throw new Error('Deactivate user response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/users/{id}/activate (ADMIN only) */
export async function activateUserAccount(id: number): Promise<UserProfile> {
  const response = await apiClient.patch<ApiResponse<UserProfile>>(
    API_ENDPOINTS.users.activate(id),
  );
  if (!response.data?.data) {
    throw new Error('Reactivate user response was empty.');
  }
  return response.data.data;
}

/** PATCH /api/v1/users/{id}/reset-password?newPassword= (ADMIN only) */
export async function resetUserPassword(id: number, newPassword: string): Promise<string> {
  const response = await apiClient.patch<ApiResponse<null>>(
    API_ENDPOINTS.users.resetPassword(id),
    undefined,
    { params: { newPassword } },
  );
  return response.data?.message || 'Password reset successfully';
}

/** PATCH /api/v1/users/{id}/role?roles={role} (ADMIN only — MANAGER, ACCOUNTANT, OPERATOR only) */
export async function updateUserRole(id: number, role: StaffRole): Promise<UserProfile> {
  const response = await apiClient.patch<ApiResponse<UserProfile>>(
    API_ENDPOINTS.users.role(id),
    undefined,
    { params: { roles: role } },
  );
  if (!response.data?.data) {
    throw new Error('Role update response was empty.');
  }
  return response.data.data;
}
