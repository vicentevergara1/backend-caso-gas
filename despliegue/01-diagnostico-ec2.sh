#!/usr/bin/env bash
set -u
printf '\n== ESTADO DE SERVICIOS ==\n'
sudo systemctl --no-pager --full status gas-el-volcan caddy 2>&1 | head -60 || true
printf '\n== PUERTOS ==\n'
sudo ss -lntp | grep -E '(:80 |:443 |:8080 |:8081 )' || true
printf '\n== BACKEND PRINCIPAL ==\n'
curl -sS --max-time 8 -o /dev/null -w 'GET /api/v1/products -> HTTP %{http_code}\n' http://127.0.0.1:8080/api/v1/products || true
printf '\n== DESPACHOS ==\n'
curl -sS --max-time 8 -o /dev/null -w 'GET /api/v1/deliveries -> HTTP %{http_code}\n' http://127.0.0.1:8081/api/v1/deliveries || true
