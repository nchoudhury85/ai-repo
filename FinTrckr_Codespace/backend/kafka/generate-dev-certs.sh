#!/usr/bin/env sh
# Dev-only TLS material for the secured Kafka broker.
#   secrets/kafka.keystore.p12      broker identity (mounted into the container)
#   secrets/client.truststore.p12   what the Spring services trust (just the broker's cert)
# Production: use certificates from your CA instead of these self-signed ones.
set -eu
out="${1:-secrets}"; pass="${KAFKA_STORE_PASSWORD:-changeit}"
mkdir -p "$out"; umask 077
rm -f "$out/kafka.keystore.p12" "$out/client.truststore.p12" "$out/kafka.crt"
keytool -genkeypair -alias kafka -keyalg RSA -keysize 2048 -validity 365 \
  -dname "CN=localhost" -ext "SAN=dns:localhost,dns:kafka,ip:127.0.0.1" \
  -storetype PKCS12 -keystore "$out/kafka.keystore.p12" -storepass "$pass" -keypass "$pass"
keytool -exportcert -alias kafka -rfc -keystore "$out/kafka.keystore.p12" -storepass "$pass" -file "$out/kafka.crt"
keytool -importcert -noprompt -alias kafka -file "$out/kafka.crt" \
  -storetype PKCS12 -keystore "$out/client.truststore.p12" -storepass "$pass"
echo "Wrote $out/kafka.keystore.p12 and $out/client.truststore.p12"
