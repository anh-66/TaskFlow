package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskStatus;

import java.time.Instant;

public record TaskStatusHistoryResponse(
        String id,
        String projectId,
        String taskId,
        String taskTitle,
        String changedBy,
        TaskStatus fromStatus,
        TaskStatus toStatus,
        Instant changedAt
) {
}
