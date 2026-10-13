#!/usr/bin/env sh
# Generates the RS256 signing key for auth-service (PKCS#8 PEM, 2048-bit).
# Usage: scripts/generate-jwt-keys.sh [output-dir]   (default ./keys)
set -eu
out="${1:-keys}"
mkdir -p "$out"
umask 077
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$out/jwt-private.pem"
echo "Wrote $out/jwt-private.pem (keep secret; never commit)."
echo "export JWT_PRIVATE_KEY_PATH=$(cd "$out" && pwd)/jwt-private.pem"
