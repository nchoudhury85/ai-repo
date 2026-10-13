# Auth Service — Login/Registration with OAuth2 and TLS

## What's implemented

- **Local auth**: register/login with email + password, BCrypt hashing (work factor 12)
- **OAuth2 login**: Google as an identity provider, auto-provisions/links a local user record
- **JWT**: access token (15 min) + refresh token (7 days), HMAC-SHA256 signed
- **Encryption in transit**: the service only accepts HTTPS traffic — see `SecurityConfig.requiresChannel(...)`.
  Any plain HTTP request is rejected, and HSTS headers tell browsers to never downgrade to HTTP.

## 1. Generate a TLS keystore (dev/local)

Personal data (passwords, tokens, profile fields) must never travel unencrypted. For local development, generate a self-signed certificate:

```bash
keytool -genkeypair -alias authservice -keyalg RSA -keysize 2048 \
  -storetype PKCS12 -keystore src/main/resources/certs/keystore.p12 \
  -validity 365 -dname "CN=localhost, OU=Dev, O=Example, L=City, ST=State, C=US" \
  -ext SAN=dns:localhost,ip:127.0.0.1 \
  -storepass changeit
```

This matches the `server.ssl.*` settings in `application.yml`. In production, replace the self-signed cert with one from a real CA (Let's Encrypt, your org's CA) — or terminate TLS at a load balancer/ingress in front of the service and keep internal traffic on a private network.

## 2. Set up Google OAuth2 credentials

1. Go to Google Cloud Console → APIs & Services → Credentials → Create OAuth client ID (Web application).
2. Set the authorized redirect URI to: `https://localhost:8443/login/oauth2/code/google`
3. Export the client ID/secret as environment variables before starting the app:

Generate the RS256 signing key once (PKCS#8 PEM; keep it secret, never commit it). Only auth-service ever needs it:

```bash
../scripts/generate-jwt-keys.sh ../keys
```

Other services fetch the matching **public** key from `https://localhost:8443/.well-known/jwks.json`. To rotate: replace the key and restart auth-service; the `kid` changes, downstream services re-fetch the JWKS on the unknown `kid`, and tokens signed by the old key return 401 so the frontend silently refreshes.

```bash
export GOOGLE_CLIENT_ID=your-client-id
export GOOGLE_CLIENT_SECRET=your-client-secret
export JWT_PRIVATE_KEY_PATH=$PWD/../keys/jwt-private.pem   # created by ../scripts/generate-jwt-keys.sh ../keys
export DB_USERNAME=auth_user
export DB_PASSWORD=auth_pass
```

## 3. Database

Create the database (schema is auto-managed via `ddl-auto: update` for dev only — use Flyway/Liquibase migrations in production):

```sql
CREATE DATABASE authdb;
CREATE USER auth_user WITH PASSWORD 'auth_pass';
GRANT ALL PRIVILEGES ON DATABASE authdb TO auth_user;
```

## 4. Run it

```bash
mvn spring-boot:run
```

Service comes up on `https://localhost:8443` (self-signed cert — your HTTP client/browser will warn about it; that's expected in dev).

## 5. Try the flows

**Register:**
```bash
curl -k -X POST https://localhost:8443/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"correcthorsebattery","name":"Jane Doe"}'
```

**Login:**
```bash
curl -k -X POST https://localhost:8443/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"correcthorsebattery"}'
```

Registration answers **202** with no tokens; the account is unusable until the emailed link is used. Login then returns an `accessToken` (JSON) and sets the refresh token as an httpOnly cookie. Use the access token as `Authorization: Bearer <token>` on protected endpoints.

## 6. Email verification

- `POST /api/auth/register` → creates an *unverified* account and emails a link to `FRONTEND_BASE_URL/verify-email?token=…` (24 h, single use, only the SHA-256 is stored).
- The frontend page POSTs the token to `POST /api/auth/verify-email` (a GET would let email scanners that prefetch links burn the token).
- `POST /api/auth/login` returns **403 `EMAIL_NOT_VERIFIED`** for an unverified account — but only after the password is correct, so wrong guesses reveal nothing.
- `POST /api/auth/resend-verification` always answers 202 (no account probing), at most one email per minute per account.
- `user.registered` is published on **verification**, so the admin user count isn't inflated by throwaway signups. Google sign-ups are verified immediately (only if Google reports `email_verified`).
- Linking Google to an *unverified* local account clears that account's password (otherwise whoever pre-registered the address could keep logging in).

Mail: with `MAIL_ENABLED=false` (default) the link is **written to the log** — dev only, since log access then equals ability to verify any address. For real mail set `MAIL_ENABLED=true`, `MAIL_FROM`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`.

## 7. Admins

- **First admin:** set `ADMIN_BOOTSTRAP_EMAILS=you@example.com` (comma-separated). That address becomes `ROLE_ADMIN` once it is *verified* (by link, by Google, or at the next startup if already verified).
- **More admins:** an admin uses `GET /api/auth/admin/users/lookup?email=` and `PUT /api/auth/admin/users/{id}/role` with `{"role":"ROLE_ADMIN"|"ROLE_USER"}` (also exposed in the admin dashboard). Guards: you can't change your own role, the target must be verified, the last admin can't be demoted, and the target's refresh tokens are revoked (an already-issued access token lives ≤ 15 min). Each change is logged as `AUDIT role change`.

## 8. Database migrations

Schema is owned by Flyway (`src/main/resources/db/migration`), and Hibernate runs with `ddl-auto: validate`. A dev database previously created by Hibernate is adopted automatically (baseline version 0; V1 is idempotent). **V2 marks existing users as verified** so nobody is locked out on upgrade. Add changes as new `V3__….sql` files — never edit an applied one.

## 9. Kafka

Defaults to plaintext localhost. For the secured broker (TLS + SASL + ACLs) see `../kafka/README.md` and run with `SPRING_PROFILES_ACTIVE=kafka-secure`.

**OAuth2 login:** open `https://localhost:8443/oauth2/authorization/google` in a browser. After Google login, you're redirected to `FRONTEND_OAUTH_REDIRECT` with `access_token`/`refresh_token` as query params.

## Production hardening checklist (not yet done here)

- [ ] Move refresh token delivery from query param to an httpOnly, Secure, SameSite=Strict cookie
- [ ] Persist refresh tokens (hashed) server-side so they can be revoked on logout/compromise
- [ ] Add rate limiting on `/api/auth/login` to blunt brute-force attempts
- [ ] Replace `ddl-auto: update` with Flyway/Liquibase migrations
- [ ] Load the JWT private key and OAuth2 client secret from a secrets manager / mounted secret, not plaintext env vars
- [ ] Support overlapping keys during rotation (publish old + new public keys in the JWKS) so rotation does not invalidate in-flight tokens
- [ ] Add email verification flow for local registrations
- [ ] Consider field-level encryption for particularly sensitive PII at rest (this implementation covers transit only, per the current requirement)
