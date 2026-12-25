import axios from 'axios';
import type { ApiResponse, NormalizedApiError } from '../types/api';

function extractRetrySeconds(message: string): number | null {
  const match = message.match(/(\d+)\s*second/i);
  if (!match) return null;
  const parsed = Number.parseInt(match[1], 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : null;
}

export function normalizeApiError(error: unknown): NormalizedApiError {
  if (axios.isAxiosError(error)) {
    const status = error.response?.status ?? null;
    const payload = error.response?.data as Partial<ApiResponse<unknown>> | undefined;

    // Network failure / backend offline / CORS blocked
    if (!error.response) {
      const isTimeout = error.code === 'ECONNABORTED';
      return {
        status: null,
        message: isTimeout
          ? 'The request timed out. Please verify the backend server is responsive and try again.'
          : 'Unable to reach the backend server. Ensure Spring Boot is running on port 8080 and try again.',
        fieldErrors: null,
        isNetworkError: true,
        isRateLimited: false,
        isUnauthorized: false,
        isForbidden: false,
        retryAfterSeconds: null,
      };
    }

    const fallbackByStatus: Record<number, string> = {
      400: 'Invalid request parameters. Please check your input and try again.',
      401: 'Authentication required or session expired.',
      403: 'You do not have permission to perform this action.',
      404: 'The requested resource was not found.',
      409: 'This request conflicts with the current record state.',
      429: 'Too many failed attempts. Your account is temporarily locked.',
      500: 'An unexpected server error occurred. Please try again later.',
    };

    const serverMessage =
      typeof payload?.message === 'string' && payload.message.trim().length > 0
        ? payload.message.trim()
        : fallbackByStatus[status ?? 0] ?? `Request failed with status ${status}.`;

    const fieldErrors =
      payload?.errors && typeof payload.errors === 'object' ? payload.errors : null;

    return {
      status,
      message: serverMessage,
      fieldErrors,
      isNetworkError: false,
      isRateLimited: status === 429,
      isUnauthorized: status === 401,
      isForbidden: status === 403,
      retryAfterSeconds: status === 429 ? extractRetrySeconds(serverMessage) : null,
    };
  }

  return {
    status: null,
    message: error instanceof Error ? error.message : 'An unexpected error occurred.',
    fieldErrors: null,
    isNetworkError: false,
    isRateLimited: false,
    isUnauthorized: false,
    isForbidden: false,
    retryAfterSeconds: null,
  };
}
