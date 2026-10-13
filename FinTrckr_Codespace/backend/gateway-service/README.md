# gateway-service (port 8440)

The single HTTPS entry point for the frontend. Routes by path to services found through the registry (`lb://name`):

| Path | Service |
|---|---|
| `/api/auth/**`, `/oauth2/**`, `/login/oauth2/**`, `/.well-known/**` | auth-service |
| `/api/dashboard/**` | dashboard-service |
| `/api/transactions/**` | transaction-service |

What it does: TLS termination, **the one CORS policy** (it strips `Origin` before forwarding so backends don't add a second, conflicting set), secure response headers, 1 MB request-size cap, edge **rate limiting of login/register/verify/resend keyed by TCP peer address** (not `X-Forwarded-For`), and it **replaces** any client-supplied `X-Forwarded-For` so downstream services can trust it.

What it deliberately does *not* do: authenticate. Each service still validates the JWT itself, so a bypass of the gateway doesn't become a bypass of auth.

## Run (dev)

```bash
# keystore for the gateway's own cert
keytool -genkeypair -alias gatewayservice -keyalg RSA -keysize 2048 \
  -storetype PKCS12 -keystore src/main/resources/certs/keystore.p12 \
  -validity 365 -dname "CN=localhost" -ext SAN=dns:localhost,ip:127.0.0.1 -storepass changeit

# one truststore with the three backend certs (run after the other services' keystores exist)
../scripts/create-dev-truststore.sh ../dev-truststore.p12
export GATEWAY_BACKEND_TRUSTSTORE=$PWD/../dev-truststore.p12
export EUREKA_USER=fintrckr EUREKA_PASSWORD=<same as discovery-service>
mvn spring-boot:run
```

Start order: discovery-service → auth/dashboard/transaction → gateway. Google console redirect URI becomes `https://localhost:8440/login/oauth2/code/google`.

## Limits to know about

- The rate limiter is in-process: with more than one gateway replica each counts separately (use Redis-backed `RequestRateLimiter` then).
- Auth-service must not be reachable except through the gateway in production; otherwise a client could talk to it directly and spoof `X-Forwarded-For`.
- No circuit breaker/retry policy is configured yet.
