import axios from "axios";
import { getAccessToken } from "./tokenStore";
import { refreshAccessToken } from "./authSession";

// These auth endpoints never trigger a refresh-and-retry: a 401 from /api/auth/login just
// means "wrong password", and a 401 from /api/auth/refresh already means the refresh failed.
// Deliberately an explicit list, NOT a "/api/auth/" prefix: authenticated auth-service calls
// such as /api/auth/admin/** must still refresh an expired access token like any other call.
const NO_REFRESH_PATHS = new Set([
  "/api/auth/login",
  "/api/auth/register",
  "/api/auth/refresh",
  "/api/auth/logout",
  "/api/auth/verify-email",
  "/api/auth/resend-verification",
]);

/**
 * Builds an axios client that attaches the Bearer access token and, on a 401, silently
 * refreshes the token once and replays the original request.
 *
 * `withCredentials` should be true ONLY for the auth service — that's the one origin the
 * refresh cookie belongs to (and the only one whose CORS config allows credentials).
 * Turning it on for the dashboard/transaction services would make the browser reject their
 * responses outright.
 */
export function createApiClient(baseURL, { withCredentials = false } = {}) {
  const client = axios.create({ baseURL, withCredentials });

  client.interceptors.request.use((config) => {
    const token = getAccessToken();
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  });

  client.interceptors.response.use(
    (response) => response,
    async (error) => {
      const original = error.config;
      const status = error.response?.status;
      const isAuthCall = typeof original?.url === "string" && NO_REFRESH_PATHS.has(original.url.split("?")[0]);

      // `_retried` caps this at one replay per request, so a token the server keeps
      // rejecting can't spin into an endless refresh loop.
      if (status !== 401 || !original || original._retried || isAuthCall) {
        return Promise.reject(error);
      }
      original._retried = true;

      try {
        const newToken = await refreshAccessToken();
        original.headers.Authorization = `Bearer ${newToken}`;
        return client(original);
      } catch {
        // Refresh failed. refreshSession() already cleared the token if the session is
        // truly over; surface the ORIGINAL 401 so callers see what actually happened.
        return Promise.reject(error);
      }
    }
  );

  return client;
}
