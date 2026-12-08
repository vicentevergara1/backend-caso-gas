#!/usr/bin/env bash
set -euo pipefail

# Inicia el contenedor MySQL de Gas El Volcán.
# Uso normal en el servidor:
#   sudo ./deploy/start-mysql.sh
#
# Variables opcionales:
#   MYSQL_ENV_FILE      archivo con MYSQL_PASSWORD y MYSQL_ROOT_PASSWORD
#   MYSQL_COMPOSE_FILE  ruta alternativa al compose

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
COMPOSE_FILE="${MYSQL_COMPOSE_FILE:-${SCRIPT_DIR}/mysql-compose.yml}"
ENV_FILE="${MYSQL_ENV_FILE:-/etc/gas-el-volcan/mysql.env}"

if ! command -v docker >/dev/null 2>&1; then
  echo "Error: Docker no está instalado o no está en PATH." >&2
  exit 1
fi

if ! docker compose version >/dev/null 2>&1; then
  echo "Error: falta el plugin 'docker compose' (se requiere Compose 2.17+)." >&2
  exit 1
fi

if [[ ! -r "${COMPOSE_FILE}" ]]; then
  echo "Error: no puedo leer el compose: ${COMPOSE_FILE}" >&2
  exit 1
fi

if [[ ! -r "${ENV_FILE}" ]]; then
  echo "Error: no puedo leer las variables de MySQL: ${ENV_FILE}" >&2
  echo "Crea el archivo desde deploy/mysql.env.example y protegelo con chmod 0600." >&2
  echo "Si el archivo es root:root, ejecuta este script con sudo." >&2
  exit 1
fi

echo "Validando configuración de Docker Compose..."
docker compose --env-file "${ENV_FILE}" -f "${COMPOSE_FILE}" config --quiet

echo "Levantando MySQL y esperando el healthcheck..."
docker compose --env-file "${ENV_FILE}" -f "${COMPOSE_FILE}" up -d --wait

echo
docker compose --env-file "${ENV_FILE}" -f "${COMPOSE_FILE}" ps
echo
echo "MySQL listo. El backend puede aplicar Flyway (V1/V2/V3) al arrancar."
