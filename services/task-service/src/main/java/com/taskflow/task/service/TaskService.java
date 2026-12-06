package com.taskflow.task.service;

import com.taskflow.task.client.ProjectClient;
import com.taskflow.task.client.NotificationClient;
import com.taskflow.common.exception.ServiceUnavailableException;
import com.taskflow.task.dto.BoardColumnResponse;
import com.taskflow.task.dto.BoardResponse;
import com.taskflow.task.dto.BoardTaskResponse;
import com.taskflow.task.dto.NotificationEventRequest;
import com.taskflow.task.dto.ProjectAccess;
import com.taskflow.task.dto.TaskAssigneeRequest;
import com.taskflow.task.dto.TaskRequest;
import com.taskflow.task.dto.TaskResponse;
import com.taskflow.task.dto.TaskAssignedNotificationRequest;
import com.taskflow.task.dto.TaskStatusHistoryResponse;
import com.taskflow.task.dto.TaskUpdateRequest;
import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskAssignee;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.entity.TaskStatusHistory;
import com.taskflow.task.entity.WorkflowColumn;
import com.taskflow.task.exception.ResourceNotFoundException;
import com.taskflow.task.exception.TaskBusinessException;
import com.taskflow.task.exception.AccessDeniedException;
import com.taskflow.task.mapper.TaskMapper;
import com.taskflow.task.repository.TaskRepository;
import com.taskflow.task.repository.TaskStatusHistoryRepository;
import com.taskflow.task.repository.WorkflowColumnRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Nghiep vu quan ly task.
 * Chong IDOR: kiem tra task ton tai va user co phai thanh vien hop le cua project.
 */
@Service
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);
    private static final int MAX_TASKS_PER_COLUMN = 200;

    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;
    private final TaskAccessService taskAccessService;
    private final ProjectClient projectClient;
    private final NotificationClient notificationClient;
    private final WorkflowColumnService workflowColumnService;
    private final WorkflowColumnRepository workflowColumnRepository;
    private final TaskStatusHistoryRepository taskStatusHistoryRepository;

    public TaskService(TaskRepository taskRepository,
                       TaskMapper taskMapper,
                       TaskAccessService taskAccessService,
                       ProjectClient projectClient,
                       NotificationClient notificationClient,
                       WorkflowColumnService workflowColumnService,
                       WorkflowColumnRepository workflowColumnRepository,
                       TaskStatusHistoryRepository taskStatusHistoryRepository) {
        this.taskRepository = taskRepository;
        this.taskMapper = taskMapper;
        this.taskAccessService = taskAccessService;
        this.projectClient = projectClient;
        this.notificationClient = notificationClient;
        this.workflowColumnService = workflowColumnService;
        this.workflowColumnRepository = workflowColumnRepository;
        this.taskStatusHistoryRepository = taskStatusHistoryRepository;
    }

    // ─── Task 4.6: Tao task moi ───────────────────────────────────────────────

    @Transactional
    public TaskResponse createTask(TaskRequest request, UUID userId) {
        ProjectAccess access = taskAccessService.requireProjectAccess(request.projectId().toString(), userId);
        double position = taskRepository
                .findMaxPositionByProjectId(request.projectId().toString())
                .map(max -> max + 1.0)
                .orElse(0.0);
        Task task = taskMapper.toEntity(request);
        task.setPosition(position);
        task.setCreatedBy(userId.toString());
        task.setOrganizationId(access.organizationId().toString());
        if (task.getStatus() == TaskStatus.DONE) {
            task.setCompletedAt(Instant.now());
        }

        List<UUID> assigneeIds = request.assigneeIds() != null ? request.assigneeIds() : List.of();
        validateAndAttachAssignees(task, request.projectId(), assigneeIds);

        Task saved = taskRepository.save(task);
        for (UUID assigneeId : assigneeIds) {
            publishTaskAssignedEvent(saved, assigneeId, access.organizationId());
        }

        taskStatusHistoryRepository.save(new TaskStatusHistory(
                UUID.randomUUID().toString(),
                saved.getProjectId(),
                saved.getId(),
                saved.getTitle(),
                userId.toString(),
                null,
                saved.getStatus(),
                Instant.now()
        ));
        return taskMapper.toResponse(saved);
    }

    @Transactional
    public TaskResponse updateTask(String taskId, UUID userId, TaskUpdateRequest request) {
        ProjectAccess access = taskAccessService.requireTaskAccess(taskId, userId);
        taskAccessService.requireManage(access);

        if ("ARCHIVED".equals(access.projectStatus())) {
            throw new TaskBusinessException("Project is archived", HttpStatus.UNPROCESSABLE_ENTITY);
        }

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));

        if (!request.version().equals(task.getVersion())) {
            throw new TaskBusinessException("Version conflict: task has been modified by someone else", HttpStatus.CONFLICT);
        }

        if (request.title() != null && !request.title().isBlank()) {
            task.setTitle(request.title().trim());
        }
        if (request.description() != null) {
            task.setDescription(request.description());
        }
        if (request.priority() != null) {
            task.setPriority(request.priority());
        }
        task.setStartDate(request.startDate());
        task.setDueDate(request.dueDate());
        task.setVersion(task.getVersion() + 1);

        return taskMapper.toResponse(taskRepository.save(task));
    }

    private void validateAndAttachAssignees(Task task, UUID projectId, List<UUID> assigneeIds) {
        if (assigneeIds.size() > 1) {
            throw new TaskBusinessException("Only one assignee allowed in MVP", HttpStatus.UNPROCESSABLE_ENTITY);
        }
        for (UUID assigneeId : assigneeIds) {
            boolean isMember;
            try {
                isMember = projectClient.getMember(projectId, assigneeId).isPresent();
            } catch (feign.RetryableException exception) {
                throw new ServiceUnavailableException("Project service is unavailable", exception);
            }
            if (!isMember) {
                throw new TaskBusinessException(
                        "Assignee " + assigneeId + " is not an active member of the project",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
            task.addAssignee(new TaskAssignee(UUID.randomUUID().toString(), task, assigneeId.toString()));
        }
    }

    // ─── Task 4.7: Danh sach task theo project ────────────────────────────────

    @Transactional(readOnly = true)
    public Page<TaskResponse> getTasksInProject(String projectId, UUID userId,
                                                 TaskStatus status,
                                                 UUID assigneeId, Pageable pageable) {
        ProjectAccess access = taskAccessService.requireProjectAccess(projectId, userId);
        String assigneeStr = taskAccessService.canManage(access)
                ? (assigneeId != null ? assigneeId.toString() : null)
                : userId.toString();
        return taskRepository
                .findByProjectIdWithFilters(projectId, status, assigneeStr, pageable)
                .map(taskMapper::toResponse);
    }

    // ─── Task 4.8: Lay task theo id ───────────────────────────────────────────

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(String taskId, UUID userId) {
        // requireTaskAccess bao ve IDOR: 404 khi task khong ton tai, 403 khi khong co quyen
        taskAccessService.requireTaskAccess(taskId, userId);
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));
        return taskMapper.toResponse(task);
    }

    // ─── Task 4.10: Xoa task ──────────────────────────────────────────────────

    @Transactional
    public void deleteTask(String taskId, UUID userId) {
        ProjectAccess access = taskAccessService.requireTaskAccess(taskId, userId);
        taskAccessService.requireManage(access);
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));
        taskStatusHistoryRepository.save(new TaskStatusHistory(
                UUID.randomUUID().toString(),
                task.getProjectId(),
                task.getId(),
                task.getTitle(),
                userId.toString(),
                task.getStatus(),
                null,
                Instant.now()
        ));
        taskRepository.delete(task);
    }

    // ─── Task 4.13: Keo tha task (PATCH /api/v1/tasks/{id}/move) ─────────────

    /**
     * Di chuyen va sap xep task tren Kanban board (keo tha).
     * Cap nhat status moi va tinh toan lai position dua tren beforeTaskId va afterTaskId.
     */
    @Transactional
    public TaskResponse moveTask(String taskId, UUID userId, com.taskflow.task.dto.TaskMoveRequest request) {
        // 1. Kiem tra ton tai task va lay thong tin (tang bao IDOR)
        ProjectAccess access = taskAccessService.requireTaskAccess(taskId, userId);

        // 2. Kiem tra project da duoc archived chua (422)
        if ("ARCHIVED".equals(access.projectStatus())) {
            throw new TaskBusinessException("Project is archived", HttpStatus.UNPROCESSABLE_ENTITY);
        }

        // 3. Lay task tu repository
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));

        // 4. Kiem tra version (optimistic locking - 409)
        if (!request.getVersion().equals(task.getVersion())) {
            throw new TaskBusinessException("Version conflict: task has been modified by someone else", HttpStatus.CONFLICT);
        }

        // 5. Xac dinh quyen
        String orgRole = access.orgRole();
        String projectRole = access.projectRole();
        UUID taskAssigneeId = task.getAssignees().stream()
                .findFirst()
                .map(TaskAssignee::getUserId)
                .map(UUID::fromString)
                .orElse(null);

        boolean isOrgOwner = "ORGANIZATION_OWNER".equals(orgRole);
        boolean isProjectManager = "PROJECT_MANAGER".equals(projectRole);
        boolean isAssignee = taskAssigneeId != null && taskAssigneeId.equals(userId);
        boolean isManage = isOrgOwner || isProjectManager;

        if (!isManage && !isAssignee) {
            throw new AccessDeniedException("Only assignee or project manager/owner can move task");
        }

        if (isAssignee && !isManage) {
            if (task.getStatus() == TaskStatus.REVIEW && request.getStatus() == TaskStatus.DONE) {
                throw new TaskBusinessException("Assignee cannot move task from REVIEW to DONE", HttpStatus.FORBIDDEN);
            }
        }

        // 6. Tinh toan position moi
        double newPosition;
        if (request.getBeforeTaskId() != null && request.getAfterTaskId() != null) {
            Task before = taskRepository.findById(request.getBeforeTaskId()).orElse(null);
            Task after = taskRepository.findById(request.getAfterTaskId()).orElse(null);
            if (before != null && after != null) {
                newPosition = (before.getPosition() + after.getPosition()) / 2.0;
            } else if (before != null) {
                newPosition = before.getPosition() + 1.0;
            } else if (after != null) {
                newPosition = after.getPosition() / 2.0;
            } else {
                newPosition = 1.0;
            }
        } else if (request.getBeforeTaskId() != null) {
            newPosition = taskRepository.findById(request.getBeforeTaskId())
                    .map(t -> t.getPosition() + 1.0)
                    .orElse(1.0);
        } else if (request.getAfterTaskId() != null) {
            newPosition = taskRepository.findById(request.getAfterTaskId())
                    .map(t -> t.getPosition() / 2.0)
                    .orElse(0.0);
        } else {
            // Khong co before/after: dat o cuoi cot moi
            double maxPos = taskRepository.findByProjectIdAndStatusOrderByPositionAsc(task.getProjectId(), request.getStatus())
                    .stream()
                    .filter(t -> !t.getId().equals(taskId))
                    .mapToDouble(Task::getPosition)
                    .max()
                    .orElse(0.0);
            newPosition = maxPos + 1.0;
        }

        TaskStatus previousStatus = task.getStatus();
        task.setStatus(request.getStatus());
        updateCompletedAt(task, previousStatus, request.getStatus());
        task.setPosition(newPosition);
        task.setVersion(task.getVersion() + 1);
        Task saved = taskRepository.save(task);
        recordStatusChange(saved, previousStatus, request.getStatus(), userId, access.organizationId());
        return taskMapper.toResponse(saved);
    }

    // ─── Task 4.11: Thay the danh sach assignee ───────────────────────────────

    /**
     * Thay the toan bo danh sach assignee cua task trong mot transaction.
     * MVP: toi da 1 assignee. Danh sach rong = bo giao.
     *
     * @param taskId  id cua task
     * @param request body chua danh sach assigneeIds
     * @param userId  user thuc hien hanh dong
     * @return TaskResponse moi nhat (ke ca assigneeIds)
     */
    @Transactional
    public TaskResponse replaceAssignees(String taskId, TaskAssigneeRequest request, UUID userId) {
        // 1. Kiem tra ton tai task va quyen truy cap (bao ve IDOR)
        ProjectAccess access = taskAccessService.requireTaskAccess(taskId, userId);

        // 2. Yeu cau quyen quan ly (PROJECT_MANAGER hoac ORGANIZATION_OWNER)
        taskAccessService.requireManage(access);

        // 3. Lay task
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));

        List<UUID> assigneeIds = request.assigneeIds() != null ? request.assigneeIds() : List.of();

        // 4. MVP: toi da 1 assignee
        if (assigneeIds.size() > 1) {
            throw new TaskBusinessException("Only one assignee allowed in MVP", HttpStatus.UNPROCESSABLE_ENTITY);
        }

        // 5. Xac thuc tung assignee la thanh vien ACTIVE cua project
        UUID projectId = UUID.fromString(task.getProjectId());
        for (UUID assigneeId : assigneeIds) {
            boolean isMember;
            try {
                isMember = projectClient.getMember(projectId, assigneeId).isPresent();
            } catch (feign.RetryableException exception) {
                throw new ServiceUnavailableException("Project service is unavailable", exception);
            }
            if (!isMember) {
                throw new TaskBusinessException(
                        "Assignee " + assigneeId + " is not an active member of the project",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
        }

        Set<String> previousAssignees = task.getAssignees().stream()
                .map(TaskAssignee::getUserId)
                .collect(Collectors.toSet());

        // 6. Thay the danh sach assignee (orphanRemoval = true tu dong xoa ban cu)
        task.getAssignees().clear();
        for (UUID assigneeId : assigneeIds) {
            task.addAssignee(new TaskAssignee(UUID.randomUUID().toString(), task, assigneeId.toString()));
        }

        Task saved = taskRepository.save(task);

        for (UUID assigneeId : assigneeIds) {
            if (!previousAssignees.contains(assigneeId.toString())) {
                publishTaskAssignedEvent(saved, assigneeId, access.organizationId());
            }
        }

        return taskMapper.toResponse(saved);
    }

    private void publishTaskAssignedEvent(Task task, UUID assigneeId, UUID organizationId) {
        try {
            notificationClient.createTaskAssigned(new TaskAssignedNotificationRequest(
                    assigneeId,
                    UUID.fromString(task.getId()),
                    task.getTitle(),
                    UUID.fromString(task.getProjectId()),
                    organizationId));
        } catch (Exception exception) {
            log.warn("Failed to send task-assigned notification for task {} to {}: {}",
                    task.getId(), assigneeId, exception.getMessage());
        }
    }


    // ─── Task 4.12: PATCH /api/v1/tasks/{id}/status ───────────────────────────────

    /** Cập nhật trạng thái task (PATCH /api/v1/tasks/{id}/status).
     *  Quy tắc phân quyền:
     *  - PM/Owner: chuyển được mọi trạng thái.
     *  - Assignee (Member): chỉ được chuyển task được giao cho mình,
     *    và chỉ trong TODO, IN_PROGRESS, REVIEW => DONE là 403.
     *  - Người khác: 403.
     *  - Project ARCHIVED: 422.
     *  - Invalid status: 400.
     *  - Version conflict: 409.
     *  Khi đổi cột, task được đặt cuối cột mới.
     */
    @Transactional
    public TaskResponse updateTaskStatus(String taskId, UUID userId, TaskStatus newStatus, Long version) {
        // 1. Kiem tra ton tai task va lay thong tin (tang bao IDOR)
        ProjectAccess access = taskAccessService.requireTaskAccess(taskId, userId);

        // 2. Kiem tra project da duoc archived chua (422)
        if ("ARCHIVED".equals(access.projectStatus())) {
            throw new TaskBusinessException("Project is archived", HttpStatus.UNPROCESSABLE_ENTITY);
        }

        // 3. Lay task tu repository de doc du lieu cung version
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + taskId));

        // 4. Kiem tra version (optimistic locking - 409)
        if (!version.equals(task.getVersion())) {
            throw new TaskBusinessException("Version conflict: task has been modified by someone else", HttpStatus.CONFLICT);
        }

        // 5. Xac dinh vai tro va quyen cua user
        String orgRole = access.orgRole();
        String projectRole = access.projectRole();
        UUID taskAssigneeId = task.getAssignees().stream()
                .findFirst()
                .map(TaskAssignee::getUserId)
                .map(UUID::fromString)
                .orElse(null);

        boolean isOrgOwner = "ORGANIZATION_OWNER".equals(orgRole);
        boolean isProjectManager = "PROJECT_MANAGER".equals(projectRole);
        boolean isAssignee = taskAssigneeId != null && taskAssigneeId.equals(userId);
        boolean isManage = isOrgOwner || isProjectManager;

        // 6. Phân quyền chuyen doi trang thai
        if (!isManage && !isAssignee) {
            throw new AccessDeniedException("Only assignee or project manager/owner can update task status");
        }

        // Assignee (Member): chi duoc chuyen trong TODO, IN_PROGRESS, REVIEW => DONE la 403
        if (isAssignee && !isManage) {
            if (task.getStatus() == TaskStatus.REVIEW && newStatus == TaskStatus.DONE) {
                throw new TaskBusinessException(
                        "Assignee cannot move task from REVIEW to DONE", HttpStatus.FORBIDDEN);
            }
        }

        TaskStatus previousStatus = task.getStatus();
        task.setStatus(newStatus);
        updateCompletedAt(task, previousStatus, newStatus);
        task.setVersion(task.getVersion() + 1);
        Task saved = taskRepository.save(task);
        recordStatusChange(saved, previousStatus, newStatus, userId, access.organizationId());
        return taskMapper.toResponse(saved);
    }

    private void recordStatusChange(Task task, TaskStatus previousStatus, TaskStatus newStatus,
                                    UUID userId, UUID organizationId) {
        if (previousStatus == null || newStatus == null || previousStatus == newStatus) {
            return;
        }
        TaskStatusHistory history = new TaskStatusHistory(
                UUID.randomUUID().toString(),
                task.getProjectId(),
                task.getId(),
                task.getTitle(),
                userId.toString(),
                previousStatus,
                newStatus,
                Instant.now()
        );
        taskStatusHistoryRepository.save(history);
        publishTaskStatusChangedEvent(task, previousStatus, newStatus, userId, organizationId);
    }

    private void updateCompletedAt(Task task, TaskStatus previousStatus, TaskStatus newStatus) {
        if (previousStatus == newStatus) {
            return;
        }
        if (newStatus == TaskStatus.DONE) {
            task.setCompletedAt(Instant.now());
        } else if (previousStatus == TaskStatus.DONE) {
            task.setCompletedAt(null);
        }
    }

    private void publishTaskStatusChangedEvent(Task task, TaskStatus previousStatus, TaskStatus newStatus,
                                               UUID actorUserId, UUID organizationId) {
        Set<UUID> recipients = task.getAssignees().stream()
                .map(TaskAssignee::getUserId)
                .map(UUID::fromString)
                .collect(Collectors.toSet());
        if (task.getCreatedBy() != null && !task.getCreatedBy().isBlank()) {
            recipients.add(UUID.fromString(task.getCreatedBy()));
        }
        recipients.remove(actorUserId);

        String message = previousStatus.name() + "->" + newStatus.name();
        for (UUID recipientId : recipients) {
            try {
                notificationClient.createEvent(new NotificationEventRequest(
                        recipientId,
                        "TASK_STATUS_CHANGED",
                        UUID.fromString(task.getId()),
                        task.getTitle(),
                        UUID.fromString(task.getProjectId()),
                        organizationId,
                        actorUserId,
                        message));
            } catch (Exception ignored) {
                // Không làm gián đoạn thao tác đổi trạng thái nếu notification-service tạm thời lỗi
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<TaskStatusHistoryResponse> getProjectTaskHistory(String projectId, UUID userId, Pageable pageable) {
        ProjectAccess access = taskAccessService.requireProjectAccess(projectId, userId);
        Page<TaskStatusHistory> history = taskAccessService.canManage(access)
                ? taskStatusHistoryRepository.findByProjectIdOrderByChangedAtDesc(projectId, pageable)
                : taskStatusHistoryRepository.findByProjectIdAndAssigneeOrderByChangedAtDesc(
                        projectId, userId.toString(), pageable);
        return history
                .map(h -> new TaskStatusHistoryResponse(
                        h.getId(),
                        h.getProjectId(),
                        h.getTaskId(),
                        h.getTaskTitle(),
                        h.getChangedBy(),
                        h.getFromStatus(),
                        h.getToStatus(),
                        h.getChangedAt()
                ));
    }

    // ─── Task 4.14: GET /api/v1/projects/{projectId}/board ────────────────────────

    /**
     * Lay Kanban board cua mot project.
     * Quy tac:
     * - Quyen requireProjectAccess: kiem tra user co phai thanh vien cua project khong (chong IDOR, tra 403 neu ngoai project).
     * - Goi ensureDefaultColumns de dam bao luon du 4 cot mac dinh (ke ca khi project chua co task).
     * - Chi dung so query co dinh (khong N+1): lay danh sach cot + 1 query lay task kem assignees (LEFT JOIN FETCH).
     * - Gioi han toi da 200 task moi cot kem co truncated.
     *
     * @param projectId id cua project
     * @param userId    id cua user goi API
     * @return BoardResponse gom cac cot va danh sach task
     */
    @Transactional
    public BoardResponse getProjectBoard(String projectId, UUID userId) {
        // 1. Kiem tra quyen truy cap project (IDOR protection: 403 neu ngoai project, 404 neu khong ton tai)
        ProjectAccess access = taskAccessService.requireProjectAccess(projectId, userId);

        // 2. Dam bao co du 4 cot mac dinh (TODO, IN_PROGRESS, REVIEW, DONE)
        workflowColumnService.ensureDefaultColumns(projectId);
        List<WorkflowColumn> columns = workflowColumnRepository.findByProjectIdOrderByPositionAsc(projectId);

        // 3. Lay tat ca task kem assignees trong 1 query co dinh duy nhat de tranh N+1
        List<Task> tasks = taskRepository.findByProjectIdWithAssigneesOrderByPositionAsc(projectId);
        if (!taskAccessService.canManage(access)) {
            String currentUserId = userId.toString();
            tasks = tasks.stream()
                    .filter(task -> task.getAssignees().stream()
                            .anyMatch(assignee -> currentUserId.equals(assignee.getUserId())))
                    .toList();
        }

        // 4. Gom nhom task theo status (tuong ung code cua column)
        Map<String, List<Task>> tasksByStatus = tasks.stream()
                .collect(Collectors.groupingBy(
                        t -> t.getStatus() != null ? t.getStatus().name() : "",
                        Collectors.toList()
                ));

        // 5. Build danh sach column kem task da gioi han va co truncated
        List<BoardColumnResponse> columnResponses = new ArrayList<>();
        for (WorkflowColumn column : columns) {
            List<Task> columnTasks = tasksByStatus.getOrDefault(column.getCode(), List.of());
            boolean truncated = columnTasks.size() > MAX_TASKS_PER_COLUMN;
            List<Task> limitedTasks = truncated
                    ? columnTasks.subList(0, MAX_TASKS_PER_COLUMN)
                    : columnTasks;

            List<BoardTaskResponse> taskResponses = limitedTasks.stream()
                    .map(taskMapper::toBoardTaskResponse)
                    .toList();

            columnResponses.add(new BoardColumnResponse(
                    column.getCode(),
                    column.getName(),
                    column.getPosition(),
                    column.getIsDone(),
                    truncated,
                    taskResponses
            ));
        }

        return new BoardResponse(columnResponses);
    }
}
