ALTER TABLE tasks
    ADD COLUMN organization_id CHAR(36) NULL,
    ADD COLUMN completed_at TIMESTAMP NULL;

CREATE INDEX idx_tasks_organization_status_due ON tasks(organization_id, status, due_date);
CREATE INDEX idx_tasks_project_priority ON tasks(project_id, priority);
CREATE INDEX idx_task_assignees_user_task ON task_assignees(user_id, task_id);
