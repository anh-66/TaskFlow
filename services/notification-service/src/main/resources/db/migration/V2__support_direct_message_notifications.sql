ALTER TABLE notifications
    MODIFY task_id CHAR(36) NULL,
    MODIFY task_name VARCHAR(255) NULL,
    MODIFY project_id CHAR(36) NULL,
    MODIFY organization_id CHAR(36) NULL,
    ADD COLUMN conversation_id CHAR(36) NULL,
    ADD COLUMN sender_user_id CHAR(36) NULL;
