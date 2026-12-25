/**
 * Standard response envelope returned by every Spring Boot REST endpoint.
 */
export interface ApiResponse<T> {
  timestamp: string;
  status: number;
  message: string;
  data: T;
  errors: Record<string, string> | null;
}

export interface NormalizedApiError {
  status: number | null;
  message: string;
  fieldErrors: Record<string, string> | null;
  isNetworkError: boolean;
  isRateLimited: boolean;
  isUnauthorized: boolean;
  isForbidden: boolean;
  retryAfterSeconds: number | null;
}
