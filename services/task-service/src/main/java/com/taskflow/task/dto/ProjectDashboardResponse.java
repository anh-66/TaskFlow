package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.List;

public record ProjectDashboardResponse(
        UUID projectId,
        String projectName,
        UUID organizationId,
        String projectStatus,
        LocalDateTime startDate,
        LocalDateTime endDate,
        long totalTasks,
        long completedTasks,
        double completionPercent,
        long overdueTasks,
        long dueSoonTasks,
        long unassignedTasks,
        Map<TaskStatus, Long> tasksByStatus,
        Map<TaskPriority, Long> tasksByPriority,
        List<MemberWorkloadResponse> memberWorkloads,
        double plannedCompletionPercent,
        String scheduleStatus,
        List<BurndownPoint> burndown,
        List<ThroughputPoint> throughput,
        double averageCycleTimeDays,
        long cycleTimeSampleCount) {
}
