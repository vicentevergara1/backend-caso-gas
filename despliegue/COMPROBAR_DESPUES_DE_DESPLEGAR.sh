#!/usr/bin/env bash
set -euo pipefail

base="${1:-https://100.48.150.111.nip.io}"
origin="${2:-https://vicentevergara1.github.io}"
headers="$(mktemp)"
trap 'rm -f "$headers"' EXIT
failed=0

for path in /api/v1/products /api/v1/categories /dispatch/api/v1/deliveries; do
  status="$(curl --silent --show-error --max-time 15 --output /dev/null --dump-header "$headers" \
    --write-out '%{http_code}' -H "Origin: $origin" "$base$path")" || status=000
  printf '%s %s\n' "$status" "$path"
  if [[ "$status" != 401 ]] || ! tr -d '\r' < "$headers" | grep -Fxiq "access-control-allow-origin: $origin"; then
    failed=1
  fi

  status="$(curl --silent --show-error --max-time 15 --output /dev/null --dump-header "$headers" \
    --write-out '%{http_code}' -X OPTIONS -H "Origin: $origin" -H 'Access-Control-Request-Method: GET' \
    -H 'Access-Control-Request-Headers: authorization' "$base$path")" || status=000
  printf '%s OPTIONS %s\n' "$status" "$path"
  if [[ "$status" != 2* ]] || ! tr -d '\r' < "$headers" | grep -Fxiq "access-control-allow-origin: $origin"; then
    failed=1
  fi
done

exit "$failed"
