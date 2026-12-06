ALTER TABLE users
    ADD COLUMN platform_role VARCHAR(20) NOT NULL DEFAULT 'USER',
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN last_login_at DATETIME(6) NULL,
    ADD COLUMN locked_at DATETIME(6) NULL,
    ADD COLUMN locked_reason VARCHAR(500) NULL;

UPDATE users SET status = 'INACTIVE' WHERE is_active = FALSE;

CREATE INDEX idx_users_created_at ON users(created_at);
CREATE INDEX idx_users_platform_role ON users(platform_role);
CREATE INDEX idx_users_status ON users(status);

CREATE TABLE admin_audit_logs (
    id CHAR(36) NOT NULL PRIMARY KEY,
    admin_user_id CHAR(36) NOT NULL,
    action VARCHAR(50) NOT NULL,
    target_type VARCHAR(30) NOT NULL,
    target_id CHAR(36) NULL,
    details TEXT NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_admin_audit_admin_created (admin_user_id, created_at),
    INDEX idx_admin_audit_action_created (action, created_at),
    INDEX idx_admin_audit_target (target_type, target_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
