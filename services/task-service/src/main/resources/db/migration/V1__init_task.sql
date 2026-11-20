-- TaskFlow Task Service - Initial schema for task_db
-- Mỗi service chỉ sở hữu database của mình; không FK xuyên database.
-- Các cột project_id / created_by / user_id chỉ lưu id (tham chiếu service khác, KHONG FK khoang database).
-- Chỉ tạo FK nội bộ trong task_db (task_assignees.task_id, task_watchers.task_id -> tasks(id)).

CREATE TABLE tasks (
    id CHAR(36) NOT NULL PRIMARY KEY,
    project_id CHAR(36) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'TODO',
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    start_date DATE NULL,
    due_date DATE NULL,
    position DOUBLE NOT NULL,
    created_by CHAR(36) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- project_id, created_by tham chiếu sang project_service / auth_service (chi luu id, KHONG FK khoang database)
CREATE INDEX idx_tasks_project_status_position ON tasks(project_id, status, position);
CREATE INDEX idx_tasks_project_due_date ON tasks(project_id, due_date);

CREATE TABLE task_assignees (
    id CHAR(36) NOT NULL PRIMARY KEY,
    task_id CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    assigned_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_task_assignees_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE,
    CONSTRAINT uq_task_assignee UNIQUE (task_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- user_id tham chiếu sang auth_service (chi luu id, KHONG FK khoang database)
CREATE INDEX idx_task_assignees_user_id ON task_assignees(user_id);

CREATE TABLE task_watchers (
    id CHAR(36) NOT NULL PRIMARY KEY,
    task_id CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_task_watchers_task FOREIGN KEY (task_id) REFERENCES tasks(id) ON DELETE CASCADE,
    CONSTRAINT uq_task_watcher UNIQUE (task_id, user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- user_id tham chiếu sang auth_service (chi luu id, KHONG FK khoang database)

CREATE TABLE workflow_columns (
    id CHAR(36) NOT NULL PRIMARY KEY,
    project_id CHAR(36),
    code VARCHAR(20) NOT NULL,
    name VARCHAR(50) NOT NULL,
    position INT NOT NULL,
    is_done BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT uq_workflow_column_project_code UNIQUE (project_id, code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- project_id tham chiếu sang project_service (chi luu id, KHONG FK khoang database)