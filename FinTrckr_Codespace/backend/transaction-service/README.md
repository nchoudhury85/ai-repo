# Transaction Service — Income, expenses, budgets, monthly summary

The core financial tracker: every endpoint requires a valid Auth-Service-issued JWT and is scoped to the caller's own `userId` — there's no path or query parameter anywhere that accepts a different user's id.

## Endpoints

| Method | Path | Does |
|---|---|---|
| POST | `/api/transactions/income` | Add income (amount, date, source, category) |
| GET | `/api/transactions/income?from=&to=&category=` | List/filter income |
| PUT | `/api/transactions/income/{id}` | Edit an income entry |
| DELETE | `/api/transactions/income/{id}` | Delete an income entry |
| POST | `/api/transactions/expenses` | Add expense (amount, date, merchant, category) |
| GET | `/api/transactions/expenses?from=&to=&category=` | List/filter expenses |
| PUT | `/api/transactions/expenses/{id}` | Edit an expense entry |
| DELETE | `/api/transactions/expenses/{id}` | Delete an expense entry |
| GET | `/api/transactions/overview` | All-time total income, total expense, balance |
| GET | `/api/transactions/summary?month=2026-09` | Monthly totals, spend-by-category, budget alerts (defaults to current month) |
| GET | `/api/transactions/budgets` | List configured monthly budget limits |
| PUT | `/api/transactions/budgets` | Set/update a category's monthly limit (upsert) |
| DELETE | `/api/transactions/budgets/{id}` | Remove a budget limit |

## Budget alerts

`GET /api/transactions/summary` returns a `budgetAlerts` array — one entry per category that has a configured limit, each with `limit`, `spent` (this month so far), and `exceeded`. There's no separate notification/email system; the frontend renders `exceeded: true` entries as a banner. Categories with no configured limit never appear here.

## How this connects to the rest of the system

- **Auth Service** issues the JWT this service validates (same shared secret as Dashboard Service — see the RS256/JWKS note in those READMEs for the recommended production fix).
- **Dashboard Service**'s "money handled" figures are fed by this service's `transaction.events` Kafka events (CREATED/UPDATED/DELETED), keeping its aggregate in sync through edits and deletes, not just creation.

## Keeping Dashboard Service in sync — fixed

Every create, edit, and delete on an income or expense publishes a `TransactionEvent` (topic `transaction.events`) carrying the record's own id and its *current* amount — not a delta. Dashboard Service's consumer upserts or deletes by that id, so an edit or delete here now correctly corrects the aggregate there too. This closes the earlier gap where only creation was published and corrections silently went unreflected.

## Setup

Same pattern as the other services:

```bash
keytool -genkeypair -alias transactionservice -keyalg RSA -keysize 2048 \
  -storetype PKCS12 -keystore src/main/resources/certs/keystore.p12 \
  -validity 365 -dname "CN=localhost, OU=Dev, O=Example, L=City, ST=State, C=US" \
  -ext SAN=dns:localhost,ip:127.0.0.1 \
  -storepass changeit
```

```sql
CREATE DATABASE transactiondb;
CREATE USER transaction_user WITH PASSWORD 'transaction_pass';
GRANT ALL PRIVILEGES ON DATABASE transactiondb TO transaction_user;
```

```bash
export JWT_JWKS_URI=https://localhost:8443/.well-known/jwks.json   # default
export DB_USERNAME=transaction_user
export DB_PASSWORD=transaction_pass
export KAFKA_BOOTSTRAP_SERVERS=localhost:9092
mvn spring-boot:run
```

Runs on `https://localhost:8445`. Tokens are verified with auth-service's public key (RS256 via JWKS); no shared secret.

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

