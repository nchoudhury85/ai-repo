# Security status

## Fixed in the most recent pass

- **Email verification** — local accounts can't log in until a one-time (24 h, hashed-at-rest) link is used; resend is throttled and never reveals whether an address exists; Google accounts count only if Google says `email_verified`. Linking Google to an *unverified* local account wipes that account's password (defends pre-registration account takeover).
- **Admin promotion** — `ADMIN_BOOTSTRAP_EMAILS` grants the first admin only once the address is verified; further changes go through an admin-only, audited endpoint that refuses self-changes, unverified targets and demoting the last admin, and revokes the target's sessions.
- **API gateway + authenticated service registry** — one HTTPS edge with a single CORS policy, edge rate limiting keyed by TCP peer (not spoofable `X-Forwarded-For`), `X-Forwarded-For` replaced rather than appended, 1 MB body cap. Eureka requires credentials so a rogue process can't register as `auth-service`.
- **Kafka security** — TLS + SASL + deny-by-default ACLs with per-service least-privilege accounts, as an opt-in `kafka-secure` profile and a compose template (**not run** — see `NOT_TESTED.md`).
- **Database migrations** — Flyway owns the schema; Hibernate only validates.
- **401 not 302** for unauthenticated `/api/**` on auth-service (oauth2Login would otherwise redirect to Google).

## Fixed in the previous pass

- **Shared HS256 secret replaced with RS256 + JWKS** (all 3 services). Only auth-service holds a private key; dashboard/transaction services verify with the public key from `/.well-known/jwks.json` and can no longer forge tokens. Tokens carry `kid` (RFC 7638 thumbprint) and `iss`; verifiers pin the algorithm to RS256 (no `alg=none`/HS256 confusion), check the issuer, and require `type=access`. Side effect: expired/missing tokens now get **401** from dashboard/transaction (they previously returned 403, which the frontend's refresh-on-401 logic could not react to).
- **Input length validation**: email ≤254, name ≤100, password 8–128 chars *and* ≤72 UTF-8 bytes (BCrypt's real limit), source/merchant ≤100, category ≤50 (also on search query params), amounts ≤15 whole digits + 2 decimals. Entity column lengths match.
- **`User.toString()` no longer prints `passwordHash`**; the same exclusion was added for `password` in the register/login DTOs and `accessToken` in `AuthResponse`.

## Fixed in the earlier pass

- **Insecure default JWT secret removed** (superseded: the shared secret no longer exists, see RS256 above). Previously `${JWT_SECRET:this-is-a-placeholder-secret-...}` meant a service deployed without setting the env var would silently sign/verify tokens with a value visible in this repo. All three now use `${JWT_SECRET}` with no fallback — missing it fails startup loudly.
- **CORS configured** (all 3 services). There was no CORS config at all before this, which meant the React app couldn't actually call these APIs cross-origin from a browser — this was a functional bug as much as a security gap. Locked to one explicit origin (`FRONTEND_ORIGIN`, default `https://localhost:3000`), not `*`.
- **OAuth2 refresh-token leak closed** (auth-service). The refresh token used to go out as a URL query parameter after Google login — visible in browser history, server access logs, and Referer headers. It's now set directly as an httpOnly, Secure, SameSite=Strict cookie and never appears in the URL.
- **Refresh tokens are now actually revocable** (auth-service). They were stateless JWTs before, which meant "logout" couldn't really invalidate one — it stayed valid until natural expiry regardless. They're now opaque random values, stored server-side as a SHA-256 hash (never the raw value), with a real `POST /api/auth/refresh` (rotates on use) and `POST /api/auth/logout` (revokes). A stolen refresh token is now something that can actually be shut off.
- **Basic rate limiting added** on `/api/auth/login` and `/api/auth/register` — previously unlimited, open to brute-force and registration spam. Current version is a single-instance in-memory limiter; see the caveat below.

## Known limitations of earlier fixes

- The rate limiter is **per-instance, in-memory**. It works correctly for one running copy of auth-service; if you scale to multiple replicas, each counts independently, so the effective limit multiplies. A shared store (Redis + bucket4j) is the standard fix, and the original design doc's plan to rate-limit at an API gateway is still the right long-term home for this.
- CORS is pinned to a single origin via one env var per service. Fine for one frontend deployment; a multi-origin setup (staging + prod, say) would need a small allow-list instead of one string.

## Not yet fixed — recommended next

1. **Kafka security is untested** and uses SASL/PLAIN-over-TLS with a self-signed certificate; production wants SCRAM or mTLS and CA-issued certs.
2. **Eureka runs over plain HTTP on loopback in dev**, so its Basic-auth credentials aren't encrypted in transit. Fine on one machine, not on a network.
3. **JWT key rotation is a hard cutover** (one key in the JWKS at a time). Publishing old + new keys during an overlap avoids a burst of 401s. The private key is a file/env var; production should use a secrets manager or KMS/HSM.
4. **Expired verification / refresh tokens are never purged** — add a scheduled cleanup.
5. **Rate limiting is per-process** (auth-service and gateway). Multiple replicas need a shared store (Redis).
6. **No password reset flow**, and no re-verification when an email changes (changing email isn't supported yet).
7. **Registration still answers 409 for an existing address**, which reveals that it is registered. Resend/verify endpoints don't leak, but register does.
8. **The dev email sender logs verification links** — must be off (`MAIL_ENABLED=true`) anywhere logs are readable by others.
9. **Stale role in access tokens** — a demoted admin's already-issued access token works until it expires (≤ 15 min).

## Frontend side of the cookie flow — implemented

The React app now uses the cookie-based session end to end: `withCredentials: true` on the auth client only (the refresh cookie belongs to this service; Dashboard/Transaction CORS has `allowCredentials=false`), silent refresh-and-retry on a 401 via `POST /api/auth/refresh`, session restore on page load, server-side revocation on logout via `POST /api/auth/logout`, and an OAuth2 redirect handler that reads only `access_token` (the backend no longer sends a refresh token in the URL).

Deployment notes that follow from how the backend sets the cookie (`SameSite=Strict`, `Secure`, path `/api/auth`):
- The frontend and auth-service must be the same *site* (e.g. `app.example.com` + `api.example.com`, or `localhost` on different ports), or the browser will never send the cookie.
- `FRONTEND_ORIGIN` must exactly match the frontend's origin on all three services.
- Rotation has no grace window, so two tabs refreshing at the very same instant can invalidate one tab's session. A short server-side grace period would close this.
