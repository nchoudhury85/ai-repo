import { createContext, useContext, useEffect, useMemo, useState, useCallback, useSyncExternalStore } from "react";
import { apiClient } from "../api/client";
import { refreshSession } from "../api/authSession";
import {
  setAccessToken,
  clearAccessToken,
  isAuthenticated,
  getAccessToken,
  subscribe,
} from "../api/tokenStore";
import { decodeJwtPayload } from "../api/jwt";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  // The token store is an external, non-React store (axios interceptors write to it too), so
  // read it with useSyncExternalStore rather than mirroring it into useState. This is not
  // just style: React runs CHILD effects before PARENT effects, so on a fresh page load at
  // /oauth2/redirect the redirect handler stores the token before this provider has
  // subscribed. A hand-rolled subscribe-in-useEffect would miss that update and leave
  // `authed` false — bouncing a successful Google sign-in straight back to /login.
  // useSyncExternalStore re-checks the store right after subscribing, so it can't miss one.
  const accessToken = useSyncExternalStore(subscribe, getAccessToken);
  const authed = Boolean(accessToken);
  const role = useMemo(() => (accessToken ? decodeJwtPayload(accessToken)?.role ?? null : null), [accessToken]);

  const [user, setUser] = useState(null);
  // True until the first "do I already have a session?" check finishes. Without this, a
  // hard refresh would briefly look logged-out (the access token lives only in memory) and
  // RequireAuth would bounce a person with a perfectly valid cookie to the login page.
  const [initializing, setInitializing] = useState(true);

  // Session restore: on first load, trade the httpOnly refresh cookie for an access token.
  // A 401 here just means "no valid session" and is the normal logged-out path, not an error.
  useEffect(() => {
    if (isAuthenticated()) {
      // Already signed in (e.g. the OAuth2 redirect handler just stored a token).
      setInitializing(false);
      return undefined;
    }

    let cancelled = false;
    refreshSession()
      .then((data) => {
        if (!cancelled) setUser({ email: data.email, name: data.name });
      })
      .catch(() => {
        // No cookie, expired, or revoked — stay logged out.
      })
      .finally(() => {
        if (!cancelled) setInitializing(false);
      });

    return () => {
      cancelled = true;
    };
  }, []);

  const isAdmin = role === "ROLE_ADMIN";

  // Registration no longer signs the person in: the backend answers 202 and emails a
  // verification link. They can log in only after opening it.
  const register = useCallback(async ({ email, password, name }) => {
    const { data } = await apiClient.post("/api/auth/register", { email, password, name });
    return data;
  }, []);

  const login = useCallback(async ({ email, password }) => {
    const { data } = await apiClient.post("/api/auth/login", { email, password });
    setAccessToken(data.accessToken);
    setUser({ email: data.email, name: data.name });
    return data;
  }, []);

  // Used by the OAuth2 redirect handler. Google login hands back only an access token (the
  // refresh token already arrived as an httpOnly cookie), so the display email comes from
  // the token's own claims.
  const setSessionFromAccessToken = useCallback((accessToken) => {
    setAccessToken(accessToken);
    const claims = decodeJwtPayload(accessToken);
    setUser({ email: claims?.email ?? null, name: null });
  }, []);

  const logout = useCallback(async () => {
    try {
      // Revokes the refresh token server-side and clears the cookie. Without this call the
      // cookie would survive "logout" and the next page load would silently sign back in.
      await apiClient.post("/api/auth/logout");
    } catch {
      // Server unreachable: still end the local session. (The cookie can't be cleared in
      // that case, so a reload may restore the session until the server is reachable again.)
    }
    clearAccessToken();
    setUser(null);
  }, []);

  return (
    <AuthContext.Provider
      value={{
        authed,
        initializing,
        user,
        role,
        isAdmin,
        register,
        login,
        logout,
        setSessionFromAccessToken,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within an AuthProvider");
  return ctx;
}
