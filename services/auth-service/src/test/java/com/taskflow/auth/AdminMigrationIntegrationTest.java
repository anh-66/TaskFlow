package com.taskflow.auth;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers(disabledWithoutDocker = true)
class AdminMigrationIntegrationTest {
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.36")
            .withDatabaseName("auth_migration_test")
            .withUsername("auth_user")
            .withPassword("auth_pass_2026");

    @Test
    void upgradesExistingV1UsersWithDefaultUserRole() throws Exception {
        Flyway.configure()
                .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .target(MigrationVersion.fromVersion("1"))
                .load()
                .migrate();

        UUID userId = UUID.randomUUID();
        try (var connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
             PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO users (id, email, password_hash, full_name, is_active, created_at, updated_at) "
                             + "VALUES (?, ?, ?, ?, TRUE, ?, ?)")) {
            insert.setBytes(1, uuidBytes(userId));
            insert.setString(2, "existing@example.invalid");
            insert.setString(3, "$2a$12$already.hashed.password.value");
            insert.setString(4, "Existing User");
            insert.setObject(5, LocalDateTime.of(2026, 1, 1, 0, 0));
            insert.setObject(6, LocalDateTime.of(2026, 1, 1, 0, 0));
            insert.executeUpdate();
        }

        Flyway.configure()
                .dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword())
                .locations("classpath:db/migration")
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .load()
                .migrate();

        try (var connection = DriverManager.getConnection(
                MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
             PreparedStatement query = connection.prepareStatement(
                     "SELECT platform_role, status, email FROM users WHERE id = ?")) {
            query.setBytes(1, uuidBytes(userId));
            try (ResultSet result = query.executeQuery()) {
                result.next();
                assertEquals("USER", result.getString("platform_role"));
                assertEquals("ACTIVE", result.getString("status"));
                assertEquals("existing@example.invalid", result.getString("email"));
            }
        }
    }

    private static byte[] uuidBytes(UUID uuid) {
        var buffer = java.nio.ByteBuffer.allocate(16);
        buffer.putLong(uuid.getMostSignificantBits());
        buffer.putLong(uuid.getLeastSignificantBits());
        return buffer.array();
    }
}
