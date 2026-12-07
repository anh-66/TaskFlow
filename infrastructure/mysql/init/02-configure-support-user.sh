#!/bin/bash
set -euo pipefail

support_user="${SUPPORT_DB_USERNAME:-support_user}"
support_password="${SUPPORT_DB_PASSWORD:-support_pass_2026}"

escape_sql_string() {
    printf '%s' "$1" | sed -e 's/\\/\\\\/g' -e "s/'/''/g"
}

escaped_user="$(escape_sql_string "$support_user")"
escaped_password="$(escape_sql_string "$support_password")"

MYSQL_PWD="${MYSQL_ROOT_PASSWORD:?MYSQL_ROOT_PASSWORD must be set}" \
    mysql --protocol=socket --user="${MYSQL_ROOT_USER:-root}" <<SQL
CREATE DATABASE IF NOT EXISTS support_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS '${escaped_user}'@'%' IDENTIFIED BY '${escaped_password}';
ALTER USER '${escaped_user}'@'%' IDENTIFIED BY '${escaped_password}';
GRANT ALL PRIVILEGES ON support_db.* TO '${escaped_user}'@'%';
FLUSH PRIVILEGES;
SQL
