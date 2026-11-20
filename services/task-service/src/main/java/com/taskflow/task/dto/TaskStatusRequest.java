package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskStatus;

/**
 * DTO cho PATCH /api/v1/tasks/{id}/status.
 * Chứa status cần cập nhật và version hiện tại (cho optimistic locking).
 */
public record TaskStatusRequest(
        TaskStatus status,
        Long version
) {
}
