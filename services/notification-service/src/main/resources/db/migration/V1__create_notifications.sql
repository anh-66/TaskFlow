CREATE TABLE notifications (
    id CHAR(36) NOT NULL PRIMARY KEY,
    recipient_user_id CHAR(36) NOT NULL,
    notification_type VARCHAR(40) NOT NULL,
    task_id CHAR(36) NOT NULL,
    task_name VARCHAR(255) NOT NULL,
    project_id CHAR(36) NOT NULL,
    organization_id CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    read_at TIMESTAMP(6) NULL,
    INDEX idx_notifications_recipient_created (recipient_user_id, created_at),
    INDEX idx_notifications_recipient_read (recipient_user_id, read_at)
);
