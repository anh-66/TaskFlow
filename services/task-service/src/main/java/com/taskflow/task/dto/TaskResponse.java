package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * DTO tra ve ve client. Khong tra Entity ra API.
 */
public record TaskResponse(
        UUID id,
        UUID projectId,
        String title,
        String description,
        TaskStatus status,
        TaskPriority priority,
        LocalDate startDate,
        LocalDate dueDate,
        Double position,
        UUID createdBy,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt,
        Long version,
        java.util.List<UUID> assigneeIds
) {
}
