package com.taskflow.task.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record OrganizationProjectProgressResponse(
        UUID projectId,
        String projectName,
        String status,
        LocalDateTime startDate,
        LocalDateTime endDate,
        long totalTasks,
        long completedTasks,
        double completionPercent,
        long overdueTasks,
        long dueSoonTasks,
        double plannedCompletionPercent,
        String scheduleStatus) {
}
