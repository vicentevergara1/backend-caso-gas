#!/bin/sh
set -eu

case "$MYSQL_USER" in
  *[!a-zA-Z0-9_]*) echo "DB_USER admite letras, números y guion bajo" >&2; exit 1 ;;
esac

MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -uroot <<SQL
CREATE DATABASE IF NOT EXISTS gas_despachos CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
GRANT ALL PRIVILEGES ON gas_despachos.* TO '$MYSQL_USER'@'%';
SQL
