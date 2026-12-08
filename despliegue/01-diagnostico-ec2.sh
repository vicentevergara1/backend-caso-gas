#!/usr/bin/env bash
set -u

printf '\n== RECURSOS ==\n'
uptime
free -h
df -h / /var

printf '\n== SERVICIOS ==\n'
for servicio in gas-el-volcan gas-el-volcan-despachos mariadb caddy; do
  systemctl --no-pager show "$servicio" -p Id -p LoadState -p ActiveState -p SubState
done

printf '\n== PUERTOS ==\n'
sudo ss -lntp | grep -E '(:80 |:443 |:8080 |:8081 |:3306 )' || true

printf '\n== PID DE MAVEN ==\n'
pgrep -f '[o]rg.codehaus.plexus.classworlds.launcher.Launcher' || true

printf '\n== BASES DE DATOS ==\n'
sudo mariadb --batch --skip-column-names \
  -e "SELECT SCHEMA_NAME FROM INFORMATION_SCHEMA.SCHEMATA WHERE SCHEMA_NAME IN ('gas_el_volcan','gas_despachos');" || true

printf '\n== SERVICIOS REST EN LOOPBACK ==\n'
for url in http://127.0.0.1:8080/api/v1/products http://127.0.0.1:8081/api/v1/deliveries; do
  curl -sS --max-time 8 -o /dev/null -w '%{url_effective} -> HTTP %{http_code}\n' "$url" || true
done
