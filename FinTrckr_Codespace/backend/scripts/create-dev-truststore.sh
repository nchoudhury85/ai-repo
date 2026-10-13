#!/usr/bin/env sh
# Builds ONE dev truststore holding the self-signed certs of auth/dashboard/transaction.
# Used by:
#   gateway-service    -> GATEWAY_BACKEND_TRUSTSTORE    (to call the HTTPS backends)
#   dashboard/transaction -> JWT_JWKS_TRUSTSTORE_PATH   (to fetch auth-service's JWKS)
# Run after creating each service's keystore (see each service README).
# Usage: scripts/create-dev-truststore.sh [output-file]   (default ./dev-truststore.p12)
set -eu
root="$(cd "$(dirname "$0")/.." && pwd)"
out="${1:-dev-truststore.p12}"
pass="${TRUSTSTORE_PASSWORD:-changeit}"
kspass="${SSL_KEYSTORE_PASSWORD:-changeit}"
rm -f "$out"
for pair in auth-service:authservice dashboard-service:dashboardservice transaction-service:transactionservice; do
  svc="${pair%%:*}"; alias="${pair##*:}"
  ks="$root/$svc/src/main/resources/certs/keystore.p12"
  [ -f "$ks" ] || { echo "Missing $ks — create the keystore first (see $svc/README.md)" >&2; exit 1; }
  tmp="$(mktemp)"
  keytool -exportcert -alias "$alias" -rfc -keystore "$ks" -storepass "$kspass" -file "$tmp"
  keytool -importcert -noprompt -alias "$alias" -file "$tmp" -storetype PKCS12 -keystore "$out" -storepass "$pass"
  rm -f "$tmp"
done
echo "Wrote $out"
echo "export GATEWAY_BACKEND_TRUSTSTORE=$(cd "$(dirname "$out")" && pwd)/$(basename "$out")"
echo "export JWT_JWKS_TRUSTSTORE_PATH=$(cd "$(dirname "$out")" && pwd)/$(basename "$out")"
