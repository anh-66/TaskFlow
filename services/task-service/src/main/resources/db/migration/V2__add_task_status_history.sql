-- TaskFlow Task Service - Task status change history
-- Lưu lịch sử thay đổi trạng thái task theo project để theo dõi quá trình làm việc của các user.

CREATE TABLE task_status_history (
    id CHAR(36) NOT NULL PRIMARY KEY,
    project_id CHAR(36) NOT NULL,
    task_id CHAR(36) NOT NULL,
    task_title VARCHAR(255) NOT NULL,
    changed_by CHAR(36) NOT NULL,
    from_status VARCHAR(20) NOT NULL,
    to_status VARCHAR(20) NOT NULL,
    changed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_task_status_history_project_changed_at ON task_status_history(project_id, changed_at DESC);
CREATE INDEX idx_task_status_history_task_id ON task_status_history(task_id);
