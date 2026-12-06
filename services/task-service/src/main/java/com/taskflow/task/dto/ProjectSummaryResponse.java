package com.taskflow.task.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ProjectSummaryResponse(
        UUID id,
        String name,
        String description,
        String priority,
        LocalDateTime startDate,
        LocalDateTime endDate,
        UUID organizationId,
        UUID createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String status,
        String myProjectRole) {
}
