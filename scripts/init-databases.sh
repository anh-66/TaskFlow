#!/usr/bin/env bash
set -euo pipefail

# =============================================================================
# TaskFlow - Database initialization script
# Creates 6 databases and a dedicated MySQL user for each service
# enforcing the "Database per Service" principle.
# =============================================================================

MYSQL_HOST="${MYSQL_HOST:-localhost}"
MYSQL_PORT="${MYSQL_PORT:-3307}"
MYSQL_ROOT_USER="${MYSQL_ROOT_USER:-root}"
MYSQL_ROOT_PASSWORD="${MYSQL_ROOT_PASSWORD:-TaskFlow_Root_2026!}"

# Map: service_name -> database_name -> service_user -> service_password
declare -A SERVICE_DB=(
    ["auth-service"]="auth_db"
    ["organization-service"]="organization_db"
    ["project-service"]="project_db"
    ["task-service"]="task_db"
    ["collaboration-service"]="collaboration_db"
    ["notification-service"]="notification_db"
    ["support-service"]="support_db"
)

declare -A SERVICE_USER=(
    ["auth-service"]="auth_user"
    ["organization-service"]="org_user"
    ["project-service"]="proj_user"
    ["task-service"]="task_user"
    ["collaboration-service"]="collab_user"
    ["notification-service"]="notif_user"
    ["support-service"]="${SUPPORT_DB_USERNAME:-support_user}"
)

declare -A SERVICE_PASSWORD=(
    ["auth-service"]="auth_pass_2026"
    ["organization-service"]="org_pass_2026"
    ["project-service"]="proj_pass_2026"
    ["task-service"]="task_pass_2026"
    ["collaboration-service"]="collab_pass_2026"
    ["notification-service"]="notif_pass_2026"
    ["support-service"]="${SUPPORT_DB_PASSWORD:-support_pass_2026}"
)

MYSQL_CMD=(mysql -h "${MYSQL_HOST}" -P "${MYSQL_PORT}" -u "${MYSQL_ROOT_USER}" -p"${MYSQL_ROOT_PASSWORD}")

echo "============================================================"
echo "TaskFlow Database Initialization"
echo "============================================================"
echo "MySQL host: ${MYSQL_HOST}:${MYSQL_PORT}"
echo ""

# Wait for MySQL to be ready
echo "Waiting for MySQL to be ready..."
for i in {1..30}; do
    if mysqladmin ping -h "${MYSQL_HOST}" -P "${MYSQL_PORT}" -u "${MYSQL_ROOT_USER}" -p"${MYSQL_ROOT_PASSWORD}" --silent 2>/dev/null; then
        echo "MySQL is ready."
        break
    fi
    echo "Attempt ${i}/30: MySQL not ready, retrying in 2s..."
    sleep 2
done

# Create databases
echo ""
echo "Creating databases..."
for service in "${!SERVICE_DB[@]}"; do
    db="${SERVICE_DB[$service]}"
    echo "  Creating database: ${db}"
    "${MYSQL_CMD[@]}" -e "CREATE DATABASE IF NOT EXISTS \`${db}\` CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
done

# Create users and grant privileges (Database per Service)
echo ""
echo "Creating MySQL users and granting privileges..."
for service in "${!SERVICE_DB[@]}"; do
    db="${SERVICE_DB[$service]}"
    user="${SERVICE_USER[$service]}"
    pass="${SERVICE_PASSWORD[$service]}"

    echo "  Creating user: ${user} for database: ${db}"
    "${MYSQL_CMD[@]}" -e "CREATE USER IF NOT EXISTS '${user}'@'%' IDENTIFIED BY '${pass}';"
    "${MYSQL_CMD[@]}" -e "GRANT ALL PRIVILEGES ON \`${db}\`.* TO '${user}'@'%';"
    "${MYSQL_CMD[@]}" -e "ALTER USER '${user}'@'%' REQUIRE NONE PASSWORD EXPIRE NEVER ACCOUNT UNLOCK;"
done

"${MYSQL_CMD[@]}" -e "FLUSH PRIVILEGES;"

echo ""
echo "============================================================"
echo "Database initialization completed successfully!"
echo "============================================================"
echo ""
echo "Summary:"
for service in "${!SERVICE_DB[@]}"; do
    printf "  %-25s | %-20s | %-15s\n" \
        "${service}" "${SERVICE_DB[$service]}" "${SERVICE_USER[$service]}"
done
echo ""
echo "IMPORTANT: Update each service's application.properties with:"
echo "  spring.datasource.url=jdbc:mysql://${MYSQL_HOST}:${MYSQL_PORT}/${DB_NAME}?useSSL=false&amp;allowPublicKeyRetrieval=true"
echo "  spring.datasource.username=${SERVICE_USER}"
echo "  spring.datasource.password=${SERVICE_PASSWORD}"
echo ""