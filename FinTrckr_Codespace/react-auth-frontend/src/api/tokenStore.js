// The access token lives only in memory — never localStorage/sessionStorage — so XSS can't
// read it out of persistent storage. The refresh token is NOT here at all anymore: the
// backend sets it as an httpOnly cookie that JavaScript can't see, and a page reload gets
// a fresh access token by calling POST /api/auth/refresh (see authSession.js).

let accessToken = null;
const listeners = new Set();

export function getAccessToken() {
  return accessToken;
}

export function setAccessToken(token) {
  accessToken = token ?? null;
  listeners.forEach((fn) => fn());
}

export function clearAccessToken() {
  accessToken = null;
  listeners.forEach((fn) => fn());
}

export function isAuthenticated() {
  return Boolean(accessToken);
}

// Lets React (AuthContext) re-render when the token changes from outside React — e.g. the
// axios interceptor swapping in a freshly refreshed token, or clearing it after a failed refresh.
export function subscribe(fn) {
  listeners.add(fn);
  return () => listeners.delete(fn);
}
