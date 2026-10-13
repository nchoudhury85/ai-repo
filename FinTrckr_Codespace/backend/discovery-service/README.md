# discovery-service (Eureka, port 8761)

Service registry. Services register as `auth-service`, `dashboard-service`, `transaction-service`; the gateway resolves them by name.

```bash
export EUREKA_USER=fintrckr
export EUREKA_PASSWORD=<at least 16 characters>   # required, no default
mvn spring-boot:run
```

Every service that registers (and the gateway) needs the same `EUREKA_USER` / `EUREKA_PASSWORD`. Without auth, any process that can reach the registry could register as `auth-service` and receive real login traffic, so there is no anonymous mode.

**Dev transport caveat:** it listens on **plain HTTP, loopback only** (`REGISTRY_BIND_ADDRESS=127.0.0.1`); Basic-auth credentials are therefore sent in cleartext on localhost. That is fine on one machine and wrong anywhere else — before running it on a network, terminate TLS in front of it (or enable `server.ssl` plus Eureka client TLS) and change the clients' `defaultZone` to `https://`.
