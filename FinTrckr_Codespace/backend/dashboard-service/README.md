# Dashboard Service — Admin & per-user analytics

## Endpoints

| Endpoint | Access | Returns |
|---|---|---|
| `GET /api/dashboard/admin/overview` | `ROLE_ADMIN` only | `totalUsers`, money handled this week/month **across all users**, 12-week and 12-month trend series |
| `GET /api/dashboard/user/overview` | any authenticated user | money handled this week/month **for the caller only**, 12-week and 12-month trend series |

There is no endpoint that lets a regular user request another user's data, and no endpoint that lets a non-admin see `totalUsers` or aggregate figures — the split is enforced at the controller level (`@PreAuthorize`), not just hidden in the frontend.

## How admin/user isolation actually works

- **Admin controller**: `@PreAuthorize("hasRole('ADMIN')")` on the whole class. A valid JWT with `role=ROLE_USER` gets a `403`, not partial data.
- **User controller**: never accepts a `userId` in the URL or query string. It reads the id from the JWT's `sub` claim (`Authentication#getPrincipal()`) after the token's signature has already been verified by `JwtAuthFilter`. There's no parameter to tamper with — the only "which user" input is the token itself.
- Both controllers require the same JWT the Auth Service issued; this service only **verifies** it (`JwtValidator`), it never issues tokens.

## Where `totalUsers` comes from

This service does **not** call Auth Service's database directly (that would break the database-per-service boundary from the architecture doc). Instead:

1. Auth Service publishes a `user.registered` Kafka event on every new account (local or Google).
2. `UserRegisteredEventListener` here consumes it and upserts a row into this service's own `user_profiles` table.
3. `totalUsers` is just `count(*)` on that local table.

This is the event-driven / CQRS-lite pattern from the original design doc, now actually wired up end to end.

## Where `Transaction` data comes from — now fully wired

Transaction Service publishes a `TransactionEvent` to the `transaction.events` topic on every income/expense **create, edit, and delete**, carrying the record's current amount and its own id (`sourceTransactionId`). `TransactionEventListener` here consumes it and upserts/deletes the matching row by that id — so an edit or delete in Transaction Service now correctly updates or removes the row here too, instead of this service only ever being able to append.

This replaced an earlier gap: the event used to fire only on create, so a corrected or deleted transaction would leave a stale, un-correctable row behind. Keying the upsert by the source record's own id instead of accumulating a running total means the aggregate is always a fresh `SUM()` over current data — immune to double-processing or out-of-order delivery, not just a counter that could drift.

## Setup

Same pattern as `auth-service`:

```bash
keytool -genkeypair -alias dashboardservice -keyalg RSA -keysize 2048 \
  -storetype PKCS12 -keystore src/main/resources/certs/keystore.p12 \
  -validity 365 -dname "CN=localhost, OU=Dev, O=Example, L=City, ST=State, C=US" \
  -ext SAN=dns:localhost,ip:127.0.0.1 \
  -storepass changeit
```

```sql
CREATE DATABASE dashboarddb;
CREATE USER dashboard_user WITH PASSWORD 'dashboard_pass';
GRANT ALL PRIVILEGES ON DATABASE dashboarddb TO dashboard_user;
```

```bash
export JWT_JWKS_URI=https://localhost:8443/.well-known/jwks.json   # default
export DB_USERNAME=dashboard_user
export DB_PASSWORD=dashboard_pass
export KAFKA_BOOTSTRAP_SERVERS=localhost:9092
mvn spring-boot:run
```

Runs on `https://localhost:8444`. Access tokens are verified with auth-service's **public** key (RS256, fetched from its JWKS endpoint, issuer and `type=access` checked). This service holds no signing secret. Keys are fetched lazily on the first authenticated request, so auth-service must be reachable then.

**Dev TLS note:** the JWKS fetch is HTTPS to a self-signed cert, so give this service a truststore:

```bash
# 1. Export auth-service's dev certificate and put it in a truststore (dev only: the JWKS fetch
#    goes over HTTPS and auth-service's cert is self-signed). Run from auth-service/.
keytool -exportcert -alias authservice -rfc -file /tmp/auth-cert.pem \
  -keystore src/main/resources/certs/keystore.p12 -storepass changeit
keytool -importcert -noprompt -alias authservice -file /tmp/auth-cert.pem \
  -storetype PKCS12 -keystore ~/fintrckr-auth-truststore.p12 -storepass changeit

# 2. Point this service at it
export JWT_JWKS_TRUSTSTORE_PATH=$HOME/fintrckr-auth-truststore.p12
```
(With a CA-signed cert in production, leave `JWT_JWKS_TRUSTSTORE_PATH` unset.)


## Not yet built

- Auth Service assigning `ROLE_ADMIN` to anyone (currently every new user defaults to `ROLE_USER` — promote a user manually in the Auth DB for now to test the admin view)
- Refresh-token-aware 401 handling (see the security notes in auth-service's README — this is now implemented there)
