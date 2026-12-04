ALTER TABLE task_status_history
    MODIFY COLUMN from_status VARCHAR(20) NULL,
    MODIFY COLUMN to_status VARCHAR(20) NULL;
