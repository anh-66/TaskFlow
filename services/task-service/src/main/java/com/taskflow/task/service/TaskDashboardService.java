package com.taskflow.task.service;

import com.taskflow.task.client.OrganizationClient;
import com.taskflow.task.client.ProjectClient;
import com.taskflow.task.dto.MemberWorkloadResponse;
import com.taskflow.task.dto.OrganizationDashboardResponse;
import com.taskflow.task.dto.OrganizationMemberResponse;
import com.taskflow.task.dto.OrganizationProjectProgressResponse;
import com.taskflow.task.dto.PersonalDashboardResponse;
import com.taskflow.task.dto.ProjectDashboardResponse;
import com.taskflow.task.dto.ProjectSummaryResponse;
import com.taskflow.task.dto.BurndownPoint;
import com.taskflow.task.dto.TaskResponse;
import com.taskflow.task.dto.ThroughputPoint;
import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.entity.TaskStatusHistory;
import com.taskflow.task.exception.AccessDeniedException;
import com.taskflow.task.exception.ResourceNotFoundException;
import com.taskflow.task.mapper.TaskMapper;
import com.taskflow.task.repository.TaskRepository;
import com.taskflow.task.repository.TaskStatusHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class TaskDashboardService {

    private final TaskRepository taskRepository;
    private final TaskStatusHistoryRepository taskStatusHistoryRepository;
    private final TaskAccessService taskAccessService;
    private final TaskMapper taskMapper;
    private final ProjectClient projectClient;
    private final OrganizationClient organizationClient;
    private final ZoneId dashboardZone;

    public TaskDashboardService(TaskRepository taskRepository,
                                TaskStatusHistoryRepository taskStatusHistoryRepository,
                                TaskAccessService taskAccessService,
                                TaskMapper taskMapper,
                                ProjectClient projectClient,
                                OrganizationClient organizationClient,
                                @org.springframework.beans.factory.annotation.Value(
                                        "${taskflow.dashboard.zone:Asia/Ho_Chi_Minh}") String dashboardZone) {
        this.taskRepository = taskRepository;
        this.taskStatusHistoryRepository = taskStatusHistoryRepository;
        this.taskAccessService = taskAccessService;
        this.taskMapper = taskMapper;
        this.projectClient = projectClient;
        this.organizationClient = organizationClient;
        this.dashboardZone = ZoneId.of(dashboardZone);
    }

    @Transactional
    public ProjectDashboardResponse getProjectDashboard(UUID projectId, UUID userId) {
        var access = taskAccessService.requireProjectAccess(projectId.toString(), userId);
        ProjectSummaryResponse project = projectClient.getProject(projectId);
        if (project == null) {
            throw new ResourceNotFoundException("Project not found: " + projectId);
        }

        taskRepository.backfillOrganizationIdForProject(projectId.toString(), access.organizationId().toString());
        LocalDate today = LocalDate.now(dashboardZone);
        var metrics = taskRepository.getProjectTaskMetrics(projectId.toString(), today, today.plusDays(7))
                .stream().findFirst().orElse(null);
        long unassigned = taskRepository.countUnassignedByProject(projectId.toString())
                .stream().findFirst().map(row -> value(row.getTaskCount())).orElse(0L);
        Map<TaskStatus, Long> statuses = emptyStatusCounts();
        taskRepository.countStatusesByProject(projectId.toString())
                .forEach(row -> statuses.put(row.getStatus(), value(row.getTaskCount())));
        Map<TaskPriority, Long> priorities = emptyPriorityCounts();
        taskRepository.countPrioritiesByProject(projectId.toString())
                .forEach(row -> priorities.put(row.getPriority(), value(row.getTaskCount())));

        Map<String, TaskRepository.MemberTaskMetrics> workloadByUser = new HashMap<>();
        taskRepository.getProjectMemberTaskMetrics(projectId.toString())
                .forEach(row -> workloadByUser.put(row.getUserId(), row));
        List<MemberWorkloadResponse> workloads = projectClient.getProjectMembers(projectId).stream()
                .map(member -> workload(member.userId().toString(), workloadByUser))
                .toList();

        long total = metrics == null ? 0 : value(metrics.getTotalTasks());
        long completed = metrics == null ? 0 : value(metrics.getCompletedTasks());
        double completion = percentage(completed, total);
        AdvancedAnalytics analytics = advancedAnalytics(projectId, today, Math.max(0, total - completed));
        LocalDate startDate = project.startDate() == null ? null : project.startDate().toLocalDate();
        LocalDate endDate = project.endDate() == null ? null : project.endDate().toLocalDate();
        double planned = plannedCompletion(startDate, endDate, today);
        return new ProjectDashboardResponse(
                projectId,
                project.name(),
                access.organizationId(),
                project.status(),
                project.startDate(),
                project.endDate(),
                total,
                completed,
                completion,
                metrics == null ? 0 : value(metrics.getOverdueTasks()),
                metrics == null ? 0 : value(metrics.getDueSoonTasks()),
                unassigned,
                statuses,
                priorities,
                workloads,
                planned,
                scheduleStatus(completion, planned, startDate, endDate, today),
                analytics.burndown(),
                analytics.throughput(),
                analytics.averageCycleTimeDays(),
                analytics.cycleTimeSampleCount());
    }

    @Transactional
    public PersonalDashboardResponse getPersonalDashboard(UUID userId) {
        LocalDate today = LocalDate.now(dashboardZone);
        List<Task> assigned = taskRepository.findAllAssignedToUser(userId.toString());
        Set<String> accessibleProjects = new HashSet<>();
        assigned.stream().map(Task::getProjectId).distinct().forEach(projectId -> {
            try {
                taskAccessService.requireProjectAccess(projectId, userId);
                accessibleProjects.add(projectId);
            } catch (AccessDeniedException | ResourceNotFoundException ignored) {
                // An old assignment must not expose task data after project access is revoked.
            }
        });
        assigned = assigned.stream()
                .filter(task -> accessibleProjects.contains(task.getProjectId()))
                .toList();
        Map<TaskStatus, List<TaskResponse>> byStatus = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) {
            byStatus.put(status, new ArrayList<>());
        }
        List<TaskResponse> overdue = new ArrayList<>();
        List<TaskResponse> dueSoon = new ArrayList<>();
        for (Task task : assigned) {
            TaskResponse response = taskMapper.toResponse(task);
            byStatus.get(task.getStatus()).add(response);
            if (task.getStatus() != TaskStatus.DONE && task.getDueDate() != null) {
                if (task.getDueDate().isBefore(today)) {
                    overdue.add(response);
                } else if (!task.getDueDate().isAfter(today.plusDays(7))) {
                    dueSoon.add(response);
                }
            }
        }
        LocalDate weekStart = today.with(DayOfWeek.MONDAY);
        Instant weekStartInstant = weekStart.atStartOfDay(dashboardZone).toInstant();
        Instant monthStartInstant = today.withDayOfMonth(1).atStartOfDay(dashboardZone).toInstant();
        return new PersonalDashboardResponse(
                userId,
                byStatus,
                overdue,
                dueSoon,
                taskRepository.countCompletedByAssigneeSince(userId.toString(), weekStartInstant),
                taskRepository.countCompletedByAssigneeSince(userId.toString(), monthStartInstant));
    }

    @Transactional
    public OrganizationDashboardResponse getOrganizationDashboard(UUID organizationId, UUID userId) {
        OrganizationMemberResponse caller = organizationClient.getMember(organizationId, userId)
                .orElseThrow(() -> new AccessDeniedException("Active organization membership required"));
        if (!"ORGANIZATION_OWNER".equals(caller.role())) {
            throw new AccessDeniedException("Organization owner access required");
        }

        List<ProjectSummaryResponse> projects = projectClient.getProjectsByOrganization(organizationId);
        List<OrganizationMemberResponse> members = organizationClient.getMembers(organizationId);
        List<String> projectIds = projects.stream().map(project -> project.id().toString()).toList();
        if (!projectIds.isEmpty()) {
            taskRepository.backfillOrganizationIdForProjects(projectIds, organizationId.toString());
        }

        LocalDate today = LocalDate.now(dashboardZone);
        List<TaskRepository.ProjectTaskMetrics> metrics = projectIds.isEmpty()
                ? List.of()
                : taskRepository.getOrganizationProjectTaskMetrics(
                        organizationId.toString(), projectIds, today, today.plusDays(7));
        Map<String, TaskRepository.ProjectTaskMetrics> metricsByProject = new HashMap<>();
        metrics.forEach(row -> metricsByProject.put(row.getProjectId(), row));
        Map<String, TaskRepository.MemberTaskMetrics> workloadByUser = new HashMap<>();
        if (!projectIds.isEmpty()) {
            taskRepository.getOrganizationMemberTaskMetrics(organizationId.toString(), projectIds)
                    .forEach(row -> workloadByUser.put(row.getUserId(), row));
        }

        List<OrganizationProjectProgressResponse> projectProgress = projects.stream()
                .map(project -> toProjectProgress(project, metricsByProject.get(project.id().toString()), today))
                .toList();
        List<MemberWorkloadResponse> workloads = members.stream()
                .map(member -> workload(member.userId().toString(), workloadByUser))
                .toList();
        long active = projects.stream().filter(project -> "ACTIVE".equals(project.status())).count();
        long archived = projects.stream().filter(project -> "ARCHIVED".equals(project.status())).count();
        long cancelled = projects.stream().filter(project -> "CANCELLED".equals(project.status())).count();
        List<OrganizationProjectProgressResponse> mostOverdue = projectProgress.stream()
                .filter(project -> project.overdueTasks() > 0)
                .sorted(Comparator.comparingLong(OrganizationProjectProgressResponse::overdueTasks).reversed())
                .limit(5)
                .toList();
        return new OrganizationDashboardResponse(
                organizationId,
                projects.size(),
                active,
                archived,
                cancelled,
                members.size(),
                projectProgress,
                workloads,
                mostOverdue);
    }

    private OrganizationProjectProgressResponse toProjectProgress(
            ProjectSummaryResponse project,
            TaskRepository.ProjectTaskMetrics metrics,
            LocalDate today) {
        long total = metrics == null ? 0 : value(metrics.getTotalTasks());
        long completed = metrics == null ? 0 : value(metrics.getCompletedTasks());
        double completion = percentage(completed, total);
        LocalDate start = project.startDate() == null ? null : project.startDate().toLocalDate();
        LocalDate end = project.endDate() == null ? null : project.endDate().toLocalDate();
        double planned = plannedCompletion(start, end, today);
        return new OrganizationProjectProgressResponse(
                project.id(),
                project.name(),
                project.status(),
                project.startDate(),
                project.endDate(),
                total,
                completed,
                completion,
                metrics == null ? 0 : value(metrics.getOverdueTasks()),
                metrics == null ? 0 : value(metrics.getDueSoonTasks()),
                planned,
                scheduleStatus(completion, planned, start, end, today));
    }

    private MemberWorkloadResponse workload(
            String userId,
            Map<String, TaskRepository.MemberTaskMetrics> metricsByUser) {
        TaskRepository.MemberTaskMetrics metrics = metricsByUser.get(userId);
        return new MemberWorkloadResponse(
                UUID.fromString(userId),
                metrics == null ? 0 : value(metrics.getTotalTasks()),
                metrics == null ? 0 : value(metrics.getActiveTasks()));
    }

    private AdvancedAnalytics advancedAnalytics(
            UUID projectId,
            LocalDate today,
            long currentRemaining) {
        LocalDate firstWeek = today.with(DayOfWeek.MONDAY).minusWeeks(11);
        Instant windowStart = firstWeek.atStartOfDay(dashboardZone).toInstant();
        List<TaskStatusHistory> history = taskStatusHistoryRepository
                .findByProjectIdAndChangedAtGreaterThanEqualOrderByChangedAtAsc(
                        projectId.toString(), windowStart);

        if (history.isEmpty()) {
            Double averageSeconds = taskRepository.findAverageCycleTimeSeconds(projectId.toString());
            long sampleCount = taskRepository.countCycleTimeSamples(projectId.toString());
            double averageDays = averageSeconds == null ? 0 : Math.round(averageSeconds / 86400.0 * 10.0) / 10.0;
            return new AdvancedAnalytics(List.of(), List.of(), averageDays, sampleCount);
        }

        Map<LocalDate, Long> remainingDeltas = new HashMap<>();
        Map<LocalDate, Long> completedByWeek = new HashMap<>();
        long totalDelta = 0;
        for (TaskStatusHistory event : history) {
            LocalDate eventDate = event.getChangedAt().atZone(dashboardZone).toLocalDate();
            long delta = remainingDelta(event.getFromStatus(), event.getToStatus());
            remainingDeltas.merge(eventDate, delta, Long::sum);
            totalDelta += delta;
            if (event.getToStatus() == TaskStatus.DONE && event.getFromStatus() != TaskStatus.DONE) {
                LocalDate weekStart = eventDate.with(DayOfWeek.MONDAY);
                completedByWeek.merge(weekStart, 1L, Long::sum);
            }
        }

        long remainingAtWindowStart = Math.max(0, currentRemaining - totalDelta);
        List<BurndownPoint> burndown = new ArrayList<>();
        List<ThroughputPoint> throughput = new ArrayList<>();
        long accumulatedDelta = 0;
        LocalDate previousCheckpoint = firstWeek.minusDays(1);
        for (int week = 0; week < 12; week++) {
            LocalDate weekStart = firstWeek.plusWeeks(week);
            LocalDate checkpoint = weekStart.plusDays(6).isAfter(today) ? today : weekStart.plusDays(6);
            for (Map.Entry<LocalDate, Long> entry : remainingDeltas.entrySet()) {
                if (entry.getKey().isAfter(previousCheckpoint) && !entry.getKey().isAfter(checkpoint)) {
                    accumulatedDelta += entry.getValue();
                }
            }
            burndown.add(new BurndownPoint(
                    checkpoint,
                    Math.max(0, remainingAtWindowStart + accumulatedDelta)));
            throughput.add(new ThroughputPoint(weekStart, completedByWeek.getOrDefault(weekStart, 0L)));
            previousCheckpoint = checkpoint;
        }

        Double averageSeconds = taskRepository.findAverageCycleTimeSeconds(projectId.toString());
        long sampleCount = taskRepository.countCycleTimeSamples(projectId.toString());
        double averageDays = averageSeconds == null ? 0 : Math.round(averageSeconds / 86400.0 * 10.0) / 10.0;
        return new AdvancedAnalytics(burndown, throughput, averageDays, sampleCount);
    }

    private long remainingDelta(TaskStatus from, TaskStatus to) {
        if (from == null) {
            return to != null && to != TaskStatus.DONE ? 1 : 0;
        }
        if (to == null) {
            return from == TaskStatus.DONE ? 0 : -1;
        }
        if (from != TaskStatus.DONE && to == TaskStatus.DONE) return -1;
        if (from == TaskStatus.DONE && to != TaskStatus.DONE) return 1;
        return 0;
    }

    private Map<TaskStatus, Long> emptyStatusCounts() {
        Map<TaskStatus, Long> result = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) result.put(status, 0L);
        return result;
    }

    private Map<TaskPriority, Long> emptyPriorityCounts() {
        Map<TaskPriority, Long> result = new EnumMap<>(TaskPriority.class);
        for (TaskPriority priority : TaskPriority.values()) result.put(priority, 0L);
        return result;
    }

    private long value(Long count) {
        return count == null ? 0L : count;
    }

    private double percentage(long numerator, long denominator) {
        return denominator == 0 ? 0 : Math.round(numerator * 1000.0 / denominator) / 10.0;
    }

    private double plannedCompletion(LocalDate start, LocalDate end, LocalDate today) {
        if (start == null || end == null || !end.isAfter(start)) {
            return start != null && end != null && !today.isBefore(end) ? 100 : 0;
        }
        if (today.isBefore(start)) return 0;
        if (!today.isBefore(end)) return 100;
        long duration = java.time.temporal.ChronoUnit.DAYS.between(start, end);
        long elapsed = java.time.temporal.ChronoUnit.DAYS.between(start, today);
        return Math.round(elapsed * 1000.0 / duration) / 10.0;
    }

    private String scheduleStatus(double completion, double planned, LocalDate start, LocalDate end,
                                  LocalDate today) {
        if (completion >= 100) return "COMPLETED";
        if (start == null || end == null) return "NO_SCHEDULE";
        if (today.isAfter(end)) return "LATE";
        return completion + 5 >= planned ? "ON_TRACK" : "BEHIND";
    }

    private record AdvancedAnalytics(
            List<BurndownPoint> burndown,
            List<ThroughputPoint> throughput,
            double averageCycleTimeDays,
            long cycleTimeSampleCount) {
    }
}
