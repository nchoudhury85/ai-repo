import axios from "axios";
import { AUTH_API_BASE_URL } from "./config";
import { setAccessToken, clearAccessToken } from "./tokenStore";

// A bare axios instance with NO interceptors, on purpose: if the refresh call itself went
// through the 401-handling interceptor, a failed refresh would try to refresh again forever.
// withCredentials is what makes the browser send (and accept updates to) the httpOnly
// refresh_token cookie on this cross-origin request.
const bareAuthClient = axios.create({
  baseURL: AUTH_API_BASE_URL,
  withCredentials: true,
});

let inFlight = null;

/**
 * Exchanges the httpOnly refresh cookie for a new access token, and stores it.
 * Resolves with the response body ({ accessToken, email, name, ... }).
 *
 * Single-flight: concurrent callers share one network request. This matters because the
 * backend ROTATES refresh tokens — each one works exactly once. If five requests hit a 401
 * at the same moment and each sent its own refresh, the first would succeed and the other
 * four would present an already-used token and fail, logging the user out for no reason.
 */
export function refreshSession() {
  if (!inFlight) {
    inFlight = bareAuthClient
      .post("/api/auth/refresh")
      .then((res) => {
        setAccessToken(res.data.accessToken);
        return res.data;
      })
      .catch((err) => {
        // Only a definitive "this refresh token is not valid" means the session is over.
        // A network blip or a 5xx shouldn't sign the person out — the cookie may still be fine.
        const status = err.response?.status;
        if (status === 401 || status === 403) {
          clearAccessToken();
        }
        throw err;
      })
      .finally(() => {
        inFlight = null;
      });
  }
  return inFlight;
}

export async function refreshAccessToken() {
  const data = await refreshSession();
  return data.accessToken;
}
