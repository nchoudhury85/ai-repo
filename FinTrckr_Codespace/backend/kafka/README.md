# Secured Kafka (dev template)

TLS on the wire + SASL/PLAIN login + ACL authorization (deny by default), one account per service with only the rights it needs:

| Principal | Topic rights |
|---|---|
| `auth-service` | write `user.registered` |
| `transaction-service` | write `transaction.events` |
| `dashboard-service` | read both topics, consumer group `dashboard-service` |
| `admin` | super user (topic/ACL management only; never given to apps) |

```bash
./generate-dev-certs.sh                 # broker keystore + client truststore in ./secrets
cp .env.example .env && $EDITOR .env    # real passwords
docker compose -f docker-compose.secure.yml up -d
./setup-acls.sh                         # creates topics + ACLs
```

Then run each service with the profile and its own credentials, e.g. for dashboard-service:

```bash
export SPRING_PROFILES_ACTIVE=kafka-secure
export KAFKA_BOOTSTRAP_SERVERS=localhost:9093
export KAFKA_TRUSTSTORE_PATH=$PWD/secrets/client.truststore.p12
export KAFKA_TRUSTSTORE_PASSWORD=<KAFKA_STORE_PASSWORD>
export KAFKA_SASL_JAAS_CONFIG='org.apache.kafka.common.security.plain.PlainLoginModule required username="dashboard-service" password="<KAFKA_DASHBOARD_PASSWORD>";'
```

All of those variables are mandatory in this profile (no defaults), so a half-configured setup refuses to start rather than quietly using plaintext.

**Status: this directory was not run where it was written** (no Docker daemon was available). The compose file, ACL script and Spring profile follow the Kafka and Spring Boot documentation but have never connected to a broker. Expect to adjust something on first run. SASL/PLAIN is acceptable only because it runs inside TLS; for production prefer SCRAM or mTLS and a CA-issued certificate.
