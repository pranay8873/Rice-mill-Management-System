/**
 * Reads the non-HttpOnly XSRF-TOKEN cookie issued by Spring Security's
 * CookieCsrfTokenRepository.withHttpOnlyFalse().
 */
const CSRF_COOKIE_NAME = 'XSRF-TOKEN';
export const CSRF_HEADER_NAME = 'X-XSRF-TOKEN';

export function getCsrfTokenFromCookie(): string | null {
  if (typeof document === 'undefined' || !document.cookie) {
    return null;
  }

  const pairs = document.cookie.split(';');
  for (const pair of pairs) {
    const trimmed = pair.trim();
    const eqIndex = trimmed.indexOf('=');
    if (eqIndex === -1) continue;
    const key = trimmed.slice(0, eqIndex).trim();
    if (key === CSRF_COOKIE_NAME) {
      const value = trimmed.slice(eqIndex + 1).trim();
      return value ? decodeURIComponent(value) : null;
    }
  }

  return null;
}
