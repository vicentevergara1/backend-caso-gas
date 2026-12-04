#!/usr/bin/env bash
set -u
BASE="https://100.48.150.111.nip.io"
ORIGIN="https://vicentevergara1.github.io"
for path in /api/v1/products /api/v1/categories /dispatch/api/v1/deliveries; do
  printf '\n%s\n' "$BASE$path"
  curl -sS -m 15 -o /dev/null -w 'HTTP %{http_code} TLS: %{ssl_verify_result}\n' -H "Origin: $ORIGIN" "$BASE$path" || true
done
printf '\nEn la EFT, las tres rutas deben responder 401 sin JWT.\n'
