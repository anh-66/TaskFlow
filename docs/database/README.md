# TaskFlow databases

Each service uses a dedicated MySQL database and account. The Docker MySQL
initialization script creates the databases/users when the MySQL data volume is
first initialized. The support service uses `support_db` and `support_user`;
configure `SUPPORT_DB_URL`, `SUPPORT_DB_USERNAME`, and `SUPPORT_DB_PASSWORD` in
the root `.env` file to match the MySQL account.

## New Docker installation

Copy `.env.example` to `.env`, set the database passwords, then start the MySQL
service. The init SQL creates `support_db` and `support_user` using the sample
password `support_pass_2026`. If you change `SUPPORT_DB_PASSWORD`, also update
the MySQL account password before starting the service.

The init SQL runs only when MySQL initializes an empty data volume. For an
existing installation, apply the manual statements below.

## Add support database to a running MySQL server

Connect as a MySQL administrator and run:

```sql
CREATE DATABASE IF NOT EXISTS support_db
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'support_user'@'%' IDENTIFIED BY 'replace-with-SUPPORT_DB_PASSWORD';
GRANT ALL PRIVILEGES ON support_db.* TO 'support_user'@'%';
FLUSH PRIVILEGES;
```

For an existing `support_user`, set its password to the same value configured
as `SUPPORT_DB_PASSWORD`:

```sql
ALTER USER 'support_user'@'%' IDENTIFIED BY 'replace-with-SUPPORT_DB_PASSWORD';
```

For the repository's local Docker MySQL instance, connect with:

```sh
mysql -h "${MYSQL_HOST:-localhost}" -P "${MYSQL_PORT:-3307}" \
  -u "${MYSQL_ROOT_USER:-root}" -p
```

The support service applies its schema through Flyway on startup.
