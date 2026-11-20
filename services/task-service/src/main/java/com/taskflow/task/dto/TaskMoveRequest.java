package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskStatus;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;

/**
 * DTO cho PATCH /api/v1/tasks/{id}/move.
 * Chứa status mới, task trước và sau (cho vị trí), và version (optimistic locking).
 */
public class TaskMoveRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "status is required")
    private TaskStatus status;

    private String beforeTaskId; // optional

    private String afterTaskId; // optional

    @NotNull(message = "version is required")
    private Long version;

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public String getBeforeTaskId() {
        return beforeTaskId;
    }

    public void setBeforeTaskId(String beforeTaskId) {
        this.beforeTaskId = beforeTaskId;
    }

    public String getAfterTaskId() {
        return afterTaskId;
    }

    public void setAfterTaskId(String afterTaskId) {
        this.afterTaskId = afterTaskId;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
