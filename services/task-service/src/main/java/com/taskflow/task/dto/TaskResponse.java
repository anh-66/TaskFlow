package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * DTO tra ve ve client. Khong tra Entity ra API.
 */
public record TaskResponse(
        UUID id,
        UUID organizationId,
        UUID projectId,
        String title,
        String description,
        TaskStatus status,
        String priority,
        UUID assigneeId,
        UUID createdBy,
        Instant createdAt,
        Instant updatedAt
) {
}