package com.taskflow.task.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Lưu lại mỗi lần thay đổi trạng thái của một task trong project.
 */
@Entity
@Table(name = "task_status_history")
public class TaskStatusHistory {

    @Id
    @Column(name = "id", length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "project_id", length = 36, nullable = false, columnDefinition = "CHAR(36)")
    private String projectId;

    @Column(name = "task_id", length = 36, nullable = false, columnDefinition = "CHAR(36)")
    private String taskId;

    @Column(name = "task_title", length = 255, nullable = false)
    private String taskTitle;

    @Column(name = "changed_by", length = 36, nullable = false, columnDefinition = "CHAR(36)")
    private String changedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 20, nullable = false)
    private TaskStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", length = 20, nullable = false)
    private TaskStatus toStatus;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    protected TaskStatusHistory() {
    }

    public TaskStatusHistory(String id, String projectId, String taskId, String taskTitle,
                             String changedBy, TaskStatus fromStatus, TaskStatus toStatus,
                             Instant changedAt) {
        this.id = id;
        this.projectId = projectId;
        this.taskId = taskId;
        this.taskTitle = taskTitle;
        this.changedBy = changedBy;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedAt = changedAt;
    }

    @PrePersist
    protected void onCreate() {
        if (id == null || id.isBlank()) {
            id = UUID.randomUUID().toString();
        }
        if (changedAt == null) {
            changedAt = Instant.now();
        }
    }

    public String getId() {
        return id;
    }

    public String getProjectId() {
        return projectId;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public TaskStatus getFromStatus() {
        return fromStatus;
    }

    public TaskStatus getToStatus() {
        return toStatus;
    }

    public Instant getChangedAt() {
        return changedAt;
    }
}
