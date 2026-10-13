# React auth pages — Login, registration, Google OAuth2 redirect

Matches the `auth-service` Spring Boot backend built earlier: same endpoints, same token shape, same OAuth2 flow.

## Files

```
src/
  api/
    config.js              service origins (auth / dashboard / transaction) from VITE_* env vars
    tokenStore.js          in-memory ACCESS token only (no localStorage; refresh token is never visible to JS)
    authSession.js         POST /api/auth/refresh via the httpOnly cookie — single-flight, shared by everything
    createApiClient.js     axios factory: attaches Bearer token; on 401 refreshes once and replays the request
    client.js              Auth Service client (withCredentials: true — owns the refresh cookie)
    dashboardClient.js     Dashboard Service client (Bearer only, withCredentials off)
    transactionClient.js   Transaction Service client (Bearer only, withCredentials off)
    jwt.js                 decodes the JWT payload client-side to read role/email (UI only, not security)
  auth/
    VerifyEmailPage.jsx      target of the emailed link; POSTs the one-time token (once, StrictMode-safe)
    CheckEmailNotice.jsx     "check your email" screen after registering
    ResendVerification.jsx   resend button (after register, and on login when EMAIL_NOT_VERIFIED)
    AuthContext.jsx         register/login/logout, session restore on load, role; used via useAuth()
    AuthLayout.jsx           shared split-screen layout (hero + form panel)
    GoogleAuthButton.jsx     redirects to the backend's /oauth2/authorization/google
    LoginPage.jsx
    RegisterPage.jsx
    OAuth2RedirectHandler.jsx   lands here after Google login, reads access_token, redirects
    RequireAuth.jsx          route guard; waits for the session-restore check before deciding
    RootRedirect.jsx         "/" -> /dashboard if signed in, else /login
    auth.css
  dashboard/
    DashboardRouter.jsx      picks AdminDashboardPage or UserDashboardPage based on role
    AdminDashboardPage.jsx   total users + money handled across all users
    AdminUsersPanel.jsx      look up a user by email, promote/demote admins
    UserDashboardPage.jsx    money handled for the signed-in user only
    MoneyHandledChart.jsx    shared bar chart with a weekly/monthly toggle
    DashboardTopbar.jsx      shared topbar (brand + logout)
    format.js                currency/date formatting helpers
    dashboard.css
  tracker/
    TrackerPage.jsx          tabs: add transaction, transactions list, monthly summary, budgets
    AddTransactionForm.jsx   income/expense toggle form, posts to transaction-service
    TransactionList.jsx      combined income+expense list, date/category filters, inline edit, delete
    MonthlySummary.jsx       month picker, totals, spend-by-category chart, budget alert banners
    BudgetManager.jsx        set/view/remove per-category monthly limits with progress bars
    OverviewKpis.jsx         total income / total expenditure / remaining balance
    categories.js            shared expense/income category lists
    tracker.css
  App.jsx                    example routing — copy into your existing app or replace it
```

## Install

```bash
npm install
npm run dev          # https needed for the Secure cookie — see "Deployment requirements"
npm test             # vitest: interceptor, email-verification flow, admin panel, jwt helper
npm run test:flow    # session/OAuth flow against a mock backend with real cookie + CORS rules
npm run build
```

The project is a Vite + React app (`index.html`, `vite.config.js`, `src/main.jsx` are included).

## Environment

```
VITE_API_BASE_URL=https://localhost:8440        # the API gateway (default) — the only origin needed
# Optional, to bypass the gateway while debugging a single service:
# VITE_DASHBOARD_API_BASE_URL=https://localhost:8444
# VITE_TRANSACTION_API_BASE_URL=https://localhost:8445
```

Everything goes through the gateway by default. Keep every value on `https://` even in local dev — the self-signed certs trigger a browser warning the first time you open the gateway origin directly, which is expected (visit `https://localhost:8440/actuator/health` once and accept it).

## Registration, verification and admins

- **Register** now answers 202 and shows "Check your email" — nobody is signed in until the address is verified. The link opens `/verify-email?token=…`; that page removes the token from the URL immediately and POSTs it.
- **Login** with an unverified account shows the server message plus a *Resend verification email* button (driven by the `EMAIL_NOT_VERIFIED` error code, not by string matching).
- **Admins** see a *Manage admins* panel on the admin dashboard (look up by email → make/remove admin). It is a convenience only; the server enforces everything (admin role, no self-change, verified targets, never the last admin).
- Silent refresh now excludes only the specific unauthenticated endpoints (`login`, `register`, `refresh`, `logout`, `verify-email`, `resend-verification`). It used to exclude everything under `/api/auth/`, which would have stopped the admin API refreshing an expired token.

## How sessions work

Two tokens, deliberately kept in different places:

| Token | Lifetime | Where it lives | Who can read it |
|---|---|---|---|
| Access token (JWT) | 15 min | JS memory only (`tokenStore.js`) | the app |
| Refresh token (opaque) | 7 days, rotated on every use | httpOnly + Secure + SameSite=Strict cookie, path `/api/auth` | the browser only — never JavaScript |

- **Login / register** — `POST /api/auth/login` and `/register` return `{ accessToken, email, name }` and *set the refresh cookie*. There is no `refreshToken` in the JSON. The auth client sends `withCredentials: true`; without it the browser silently discards the `Set-Cookie` on a cross-origin response.
- **Silent refresh on 401** — `createApiClient` catches a 401, calls `POST /api/auth/refresh` (cookie in, new access token out), and replays the original request once. Callers never see the expiry. Calls to `/api/auth/*` themselves are excluded, so a wrong-password 401 is just an error, not a refresh attempt.
- **Single-flight refresh** — the backend *rotates* refresh tokens, so each works exactly once. If several requests 401 together they share one refresh call; otherwise the first would succeed and the rest would present a used token and log the user out.
- **Only a definitive 401/403 from `/refresh` ends the session.** A network error or 5xx leaves the person signed in so a blip doesn't log them out.
- **Reload / new tab** — the access token is memory-only, so on load `AuthProvider` calls `/refresh` once to restore the session. `RequireAuth` and `RootRedirect` wait for that check (`initializing`) so a valid session never flashes the login page.
- **Logout** — `POST /api/auth/logout` revokes the refresh token server-side and clears the cookie, *then* local state is cleared. Skipping the server call would let the next reload sign straight back in.
- **Google OAuth2** — `GoogleAuthButton` does a full-page redirect to `/oauth2/authorization/google`. The backend sets the refresh cookie on the redirect response and sends the browser to `FRONTEND_OAUTH_REDIRECT` with **only** `?access_token=...`. `OAuth2RedirectHandler` stores it and `navigate(..., { replace: true })` swaps the token-bearing URL out of the address bar and history. Any `refresh_token` param is ignored.
- **`withCredentials` is only on the auth client, on purpose.** Dashboard/Transaction services answer CORS with `allowCredentials=false`; a credentialed request to them is rejected by the browser outright.

## Deployment requirements for the cookie flow

- **Same site.** The cookie is `SameSite=Strict`, so the browser only sends it when the frontend and Auth Service are the same *site*. `https://localhost:3000` → `https://localhost:8443` qualifies (ports don't count); so would `app.example.com` → `api.example.com`. A frontend on an unrelated domain will never have the cookie sent, and silent refresh will quietly fail.
- **CORS origin must match exactly.** Each backend service allows one origin, `FRONTEND_ORIGIN` (default `https://localhost:3000`). Vite's default dev server is `http://localhost:5173`, which won't match — run it on `https` port `3000` or set `FRONTEND_ORIGIN` on all three services to whatever you use.
- **HTTPS everywhere**, including the frontend in dev: the cookie is `Secure`.

## Known gaps

- **Two tabs refreshing at the same instant** can lose a race: rotation has no grace window, so one tab's refresh may present an already-rotated token and sign that tab out. Rare; a short server-side grace period (or a cross-tab lock) would close it.
- **Logout with the server unreachable** clears local state but can't revoke the cookie, so a reload may restore the session once the server is back.
- **The OAuth access token still passes through a URL** (briefly, 15-minute lifetime, removed from history immediately). A one-time exchange code redeemed over XHR would avoid it entirely.
- No "forgot password" flow — the form copy and layout leave room for a link under the password field.
