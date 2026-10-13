#!/usr/bin/env sh
# Creates the topics and the least-privilege ACLs, using the admin account over the secured
# listener. Run after `docker compose up`. Reads passwords from ./.env.
set -eu
cd "$(dirname "$0")"
set -a; . ./.env; set +a
C=fintrckr-kafka
BIN=/opt/kafka/bin

docker exec -i "$C" sh -c "cat > /tmp/admin.properties" <<PROPS
security.protocol=SASL_SSL
sasl.mechanism=PLAIN
sasl.jaas.config=org.apache.kafka.common.security.plain.PlainLoginModule required username="admin" password="${KAFKA_ADMIN_PASSWORD}";
ssl.truststore.location=/etc/kafka/secrets/client.truststore.p12
ssl.truststore.type=PKCS12
ssl.truststore.password=${KAFKA_STORE_PASSWORD}
PROPS
# (the broker's own cert is in client.truststore.p12 too, which is what the admin client trusts)
BS=localhost:9093
run() { docker exec "$C" "$BIN/$1" --bootstrap-server "$BS" --command-config /tmp/admin.properties "${@:2}"; }

for t in user.registered transaction.events; do
  run kafka-topics.sh --create --if-not-exists --topic "$t" --partitions 3 --replication-factor 1
done

# auth-service: may only WRITE user.registered
run kafka-acls.sh --add --allow-principal User:auth-service --operation Write --operation Describe --topic user.registered
# transaction-service: may only WRITE transaction.events
run kafka-acls.sh --add --allow-principal User:transaction-service --operation Write --operation Describe --topic transaction.events
# dashboard-service: may only READ both topics, as its own consumer group
for t in user.registered transaction.events; do
  run kafka-acls.sh --add --allow-principal User:dashboard-service --operation Read --operation Describe --topic "$t"
done
run kafka-acls.sh --add --allow-principal User:dashboard-service --operation Read --group dashboard-service
run kafka-acls.sh --list
