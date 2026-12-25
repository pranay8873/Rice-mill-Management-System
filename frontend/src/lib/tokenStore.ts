/**
 * Strictly in-memory JWT access token store.
 * Access tokens are NEVER written to localStorage, sessionStorage, or cookies.
 */
let accessToken: string | null = null;

export function getAccessToken(): string | null {
  return accessToken;
}

export function setAccessToken(token: string | null): void {
  accessToken = token && token.trim().length > 0 ? token.trim() : null;
}

export function clearAccessToken(): void {
  accessToken = null;
}
