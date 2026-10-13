# Backend — three Spring Boot microservices

| Service | Port | Responsibility |
|---|---|---|
| `auth-service` | 8443 | Registration, login, Google OAuth2, JWT issuance, revocable refresh tokens |
| `dashboard-service` | 8444 | Admin (platform-wide) and per-user analytics, fed by Kafka events |
| `transaction-service` | 8445 | Income/expense tracking, filters, monthly summaries, budget limits/alerts |
| `gateway-service` | 8440 | Single HTTPS entry point for the frontend: routing, CORS, edge rate limiting |
| `discovery-service` | 8761 | Eureka service registry (authenticated) |

Each service owns its own database and is independently runnable — see the README inside each folder for setup (TLS keystore, DB, environment variables). The frontend talks only to the gateway, which finds the services through the registry; services talk to each other asynchronously via Kafka (`user.registered`, `transaction.events`). Database schemas are managed by Flyway migrations. Start order: Postgres + Kafka → discovery → auth/dashboard/transaction → gateway.

**Read `NOT_TESTED.md` before relying on any of this** — it lists what has and hasn't actually been executed.

**Shared setup across all three:**
- Tokens are **RS256**: only auth-service holds a key (`JWT_PRIVATE_KEY_PATH`, generate with `scripts/generate-jwt-keys.sh`). Dashboard and transaction services verify via auth-service's JWKS endpoint (`JWT_JWKS_URI`) and hold no secret. In dev, give them a truststore for auth-service's self-signed cert (`JWT_JWKS_TRUSTSTORE_PATH`) — see their READMEs.
- All require `FRONTEND_ORIGIN` to be set if your frontend runs somewhere other than `https://localhost:3000` (CORS is locked to one explicit origin).
- All are HTTPS-only — generate a self-signed keystore per service using the `keytool` command in that service's README.

See `SECURITY_SUMMARY.md` for what's been hardened so far and what's still open.

**Common environment** (all services): `EUREKA_USER`, `EUREKA_PASSWORD` (or `EUREKA_ENABLED=false` to run a service on its own). Auth-service additionally: `ADMIN_BOOTSTRAP_EMAILS`, `FRONTEND_BASE_URL`, `MAIL_*`/`SMTP_*`.

**Tests:** `mvn test` in each service. Frontend: `npm test` and `npm run test:flow` in the frontend project.
