package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskStatus;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record PersonalDashboardResponse(
        UUID userId,
        Map<TaskStatus, List<TaskResponse>> tasksByStatus,
        List<TaskResponse> overdueTasks,
        List<TaskResponse> dueSoonTasks,
        long completedThisWeek,
        long completedThisMonth) {
}
