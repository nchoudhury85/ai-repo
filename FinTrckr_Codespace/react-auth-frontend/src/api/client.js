import { createApiClient } from "./createApiClient";
import { AUTH_API_BASE_URL } from "./config";

// Auth Service client. withCredentials is required here so the browser stores the
// httpOnly refresh_token cookie that login/register respond with, and sends it back on
// /api/auth/refresh and /api/auth/logout.
export const apiClient = createApiClient(AUTH_API_BASE_URL, { withCredentials: true });

// Kept as a named export because GoogleAuthButton builds its redirect URL from it.
export const API_BASE_URL = AUTH_API_BASE_URL;
