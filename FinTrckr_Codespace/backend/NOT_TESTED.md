# What has and hasn't been tested

Written honestly at the end of this work. "Run" means the code was actually executed and its result observed. Everything else is reasoning, reading, or syntax checking.

## The constraint behind most of this

The sandbox this was built in could not reach Maven Central (the proxy refused it), so **no Spring Boot module was ever compiled by Maven, and no Spring application was ever started.** Spring, Spring Security, Spring Cloud, Spring Data, JJWT, Lombok, Hibernate and Flyway jars were all unavailable. There was also no Docker daemon and no Kafka broker. A real PostgreSQL server and Node/npm were available.

## Actually run (and what it proves)

| What | Result | Proves |
|---|---|---|
| `RsaKeyMaterial` (5 tests) incl. RFC 7638 thumbprint vector; key id cross-checked against OpenSSL | pass | JWKS/kid generation is correct; PKCS#1, tiny and garbage keys rejected |
| `TruststoreSslContext` against a real local HTTPS server | pass | trusts only the pinned cert; wrong cert → handshake failure |
| Auth service logic (22 tests): email verification, admin role rules, Google account linking, `AdminRoles`, `TokenHasher` | pass | the **real service source** run against hand-written stand-ins for Spring/Lombok/the database |
| Same tests with deliberate bugs injected (no expiry check, no cooldown, last-admin guard off/over-strict) | 4 failures | the tests can actually fail |
| Gateway `FixedWindowRateLimiter` (5 tests) | pass | sliding-window logic |
| Flyway SQL files executed with `psql` on real PostgreSQL: fresh DB, and a legacy Hibernate-style DB containing a user | pass | the SQL is valid, idempotent, and upgrades existing users to verified |
| Script comparing every JPA entity's columns/nullability to the migrated schema | 0 problems | column names and NOT NULL agree (types and lengths are **not** compared) |
| Frontend: `vitest` (20 tests) + session/OAuth flow script (12) + `vite build` | pass | refresh/retry logic, verification pages, admin panel, cookie + CORS behaviour **against a mock server I wrote** |
| `create-dev-truststore.sh`, `generate-dev-certs.sh` (cert part), `sh -n` on all scripts | ran / parsed | scripts work |
| Every Java file (117) through `javac` | no syntax errors | **syntax only** — not types, imports or wiring |

## Written but never executed

**Anything that needs the Spring/JJWT/Lombok classpath.** Expect to find a few compile errors or wiring mistakes on the first `mvn test`; that is the single most likely thing to go wrong.

- All Spring configuration and wiring: `SecurityConfig` (all services), `JwtDecoderConfig`, `JwtKeyConfig`, `JwksController`, controllers, exception handlers, `@PreAuthorize` on the admin endpoints, `@EnableMethodSecurity`.
- `JwtService` (JJWT 0.12 API) and the tests written for it: `JwtServiceTest`, `AuthServiceTest`, `JwtDecoderConfigTest`, `AccessTokenTypeValidatorTest`. **Shipped, never run.** `JwtDecoderConfigTest` is the most valuable one to run: it exercises algorithm confusion, `alg=none`, wrong issuer, wrong key with the same `kid`.
- JPA: entity mappings against Hibernate's `ddl-auto: validate` (types/lengths), the JPQL `revokeAllForUser`, derived queries (`countByRole`, `findFirstByUserIdOrderByCreatedAtDesc`), Lombok-generated code (`@Builder.Default`, `@ToString.Exclude`).
- **Flyway itself** (its version table, `baseline-on-migrate` behaviour, checksum handling) — only the SQL was run, via `psql`.
- Bean Validation: `@MaxUtf8Bytes`, the length/`@Digits` limits, and Spring 6.1 method-parameter validation on `@RequestParam`.
- Email: `SmtpEmailSender` and real delivery; the dev logging sender was never started either.
- **Gateway:** route predicates, `lb://` resolution of HTTPS instances, the `DedupeResponseHeader`/`RemoveRequestHeader=Origin` CORS arrangement, `SecureHeaders`, `RequestSize`, `x-forwarded.for-append=false`, the `httpclient.ssl.trust-store` property names, `AuthRateLimitGlobalFilter`, and Google OAuth through the gateway (`forward-headers-strategy: framework`, redirect URI). Spring Cloud 2023.0.3 + Boot 3.3.4 compatibility is from documentation, not from a build.
- **Eureka:** registration of HTTPS instances, Basic-auth credentials embedded in `defaultZone`, the secured registry config.
- **Kafka security:** `docker-compose.secure.yml`, `setup-acls.sh`, the `kafka-secure` profile. No broker was ever started; the env-var → broker-property mapping, the ACL commands and the SASL/TLS handshake are unverified. Also unverified: that the services still publish/consume correctly with the new dashboard event timing (`user.registered` now fires on verification).

## Not tested at all, in any form

- Anything in a real browser: layout/CSS of the new pages, accessibility, Chrome's handling of self-signed certs and the `Secure`/`SameSite=Strict` cookie through the gateway origin.
- The frontend against the real backend. All frontend tests use mock servers that encode my understanding of the API contract; if the backend differs, they would still pass.
- Concurrency and scale: the in-memory rate limiters under load or multiple replicas; two tabs refreshing at once; database behaviour under concurrent registration/verification.
- Time-dependent behaviour in real conditions: 24 h link expiry across real clocks/timezones, clock skew between services validating `exp`.
- Key rotation end to end (replace key → restart → downstream re-fetch → silent refresh).
- Upgrading a real existing database through the Flyway-managed application start (as opposed to the SQL).
- Security review by a person: nothing here has had a penetration test or independent review.
- Performance, memory, startup time, graceful shutdown.

## Suggested first steps when you run it

1. `mvn -q test` in each service; fix any compile errors first.
2. Start Postgres, then discovery → auth → dashboard → transaction → gateway; watch for Flyway output and Hibernate validation errors.
3. Run `JwtDecoderConfigTest` and `TruststoreSslContextTest` specifically — they cover the crypto trust path.
4. Walk the flow by hand: register → copy the link from the auth log → verify → log in → admin promote.
5. Only then try `kafka-secure`.
