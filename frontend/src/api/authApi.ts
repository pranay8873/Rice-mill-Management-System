import { API_ENDPOINTS } from '../config/env';
import { CSRF_HEADER_NAME } from '../lib/csrf';
import { setAccessToken } from '../lib/tokenStore';
import type { ApiResponse } from '../types/api';
import type { ChangePasswordPayload, LoginCredentials, UserProfile } from '../types/auth';
import {
  apiClient,
  authHttpClient,
  ensureCsrfToken,
  refreshAccessTokenSingleFlight,
} from './client';

/**
 * POST /api/v1/auth/login
 * Content-Type: application/x-www-form-urlencoded (username, password)
 */
export async function loginRequest(credentials: LoginCredentials): Promise<string> {
  const formBody = new URLSearchParams();
  formBody.append('username', credentials.username.trim());
  formBody.append('password', credentials.password);

  const response = await authHttpClient.post<ApiResponse<string>>(
    API_ENDPOINTS.auth.login,
    formBody.toString(),
    {
      headers: {
        'Content-Type': 'application/x-www-form-urlencoded',
      },
    },
  );

  const token = response.data?.data;
  if (!token || typeof token !== 'string') {
    throw new Error('Login response did not contain an access token.');
  }

  setAccessToken(token);
  return token;
}

/**
 * POST /api/v1/auth/refresh (cookie + X-XSRF-TOKEN)
 */
export async function refreshTokenRequest(): Promise<string> {
  return refreshAccessTokenSingleFlight();
}

/**
 * POST /api/v1/auth/logout (cookie + X-XSRF-TOKEN)
 */
export async function logoutRequest(): Promise<void> {
  const csrfToken = await ensureCsrfToken();
  const headers: Record<string, string> = {};
  if (csrfToken) {
    headers[CSRF_HEADER_NAME] = csrfToken;
  }

  await authHttpClient.post<ApiResponse<null>>(
    API_ENDPOINTS.auth.logout,
    undefined,
    { headers },
  );
}

/**
 * GET /api/v1/auth/me (Bearer access token)
 */
export async function fetchCurrentUser(): Promise<UserProfile> {
  const response = await apiClient.get<ApiResponse<UserProfile>>(API_ENDPOINTS.auth.me);
  if (!response.data?.data) {
    throw new Error('Current user profile response was empty.');
  }
  return response.data.data;
}

/**
 * POST /api/v1/auth/change-password?currentPassword=&newPassword=
 * Revokes all refresh tokens on the backend upon success.
 */
export async function changePasswordRequest(payload: ChangePasswordPayload): Promise<string> {
  const response = await apiClient.post<ApiResponse<null>>(
    API_ENDPOINTS.auth.changePassword,
    undefined,
    {
      params: {
        currentPassword: payload.currentPassword,
        newPassword: payload.newPassword,
      },
    },
  );
  return response.data?.message || 'Password changed successfully';
}
