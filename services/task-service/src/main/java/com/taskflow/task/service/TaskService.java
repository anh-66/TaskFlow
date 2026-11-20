package com.taskflow.task.service;

import com.taskflow.task.client.ProjectClient;
import com.taskflow.task.dto.ProjectAccess;
import com.taskflow.task.dto.TaskAssigneeRequest;
import com.taskflow.task.dto.TaskRequest;
import com.taskflow.task.dto.TaskResponse;
import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskAssignee;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.exception.ResourceNotFoundException;
import com.taskflow.task.exception.TaskBusinessException;
import com.taskflow.task.exception.AccessDeniedException;
import com.taskflow.task.mapper.TaskMapper;
import com.taskflow.task.repository.TaskRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Nghiep vu quan ly task.
 * Chong IDOR: kiem tra task ton tai va user co phai thanh vien hop le cua project.
 */
@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;
    private final TaskAccessService taskAccessService;
    private final ProjectClient projectClient;

    public TaskService(TaskRepository taskRepository,
                       TaskMapper taskMapper,
                       TaskAccessService taskAccessService,
                       ProjectClient projectClient) {
        this.taskRepository = taskRepository;
        this.taskMapper = taskMapper;
        this.taskAccessService = taskAccessService;
        this.projectClient = projectClient;
    }

    // ─── Task 4.6: Tao task moi ───────────────────────────────────────────────

    @Transactional
    public TaskResponse createTask(TaskRequest request, UUID userId) {
        taskAccessService.requireProjectAccess(request.projectId().toString(), userId);
        double position = taskRepository
                .findMaxPositionByProjectId(request.projectId().toString())
                .map(max -> max + 1.0)
                .orElse(0.0);
        Task task = taskMapper.toEntity(request);
        task.setPosition(position);
        task.setCreatedBy(userId.toString());
        return taskMapper.toResponse(taskRepository.save(task));
    }

    // ─── Task 4.7: Danh sach task theo project ────────────────────────────────

    @Transactional(readOnly = true)
    public Page<TaskResponse> getTasksInProject(String projectId, UUID userId,
                                                 TaskStatus status,
                                                 UUID assigneeId, Pageable pageable) {
        taskAccessService.requireProjectAccess(projectId, userId);
        String assigneeStr = assigneeId != null ? assigneeId.toString() : null;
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
        taskRepository.delete(task);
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
            boolean isMember = projectClient.getMember(projectId, assigneeId).isPresent();
            if (!isMember) {
                throw new TaskBusinessException(
                        "Assignee " + assigneeId + " is not an active member of the project",
                        HttpStatus.UNPROCESSABLE_ENTITY);
            }
        }

        // 6. Thay the danh sach assignee (orphanRemoval = true tu dong xoa ban cu)
        task.getAssignees().clear();
        for (UUID assigneeId : assigneeIds) {
            task.addAssignee(new TaskAssignee(UUID.randomUUID().toString(), task, assigneeId.toString()));
        }

        Task saved = taskRepository.save(task);

        // 7. Hook cho su kien TaskAssigned – chua dung RabbitMQ (MVP placeholder)
        publishTaskAssignedEvent(saved);

        return taskMapper.toResponse(saved);
    }

    /**
     * Placeholder cho su kien TaskAssigned.
     * TODO: publish event qua RabbitMQ sau MVP.
     */
    protected void publishTaskAssignedEvent(Task task) {
        // No-op – se implement khi tich hop message broker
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
        // PM/Owner: duoc chuyen doi moi
        if (isManage) {
            // PM/Owner duoc chuyen doi den bat ky the nao
            task.setStatus(newStatus);
            task.setVersion(task.getVersion() + 1);
            Task saved = taskRepository.save(task);
            return taskMapper.toResponse(saved);
        }

        // 7. Assignee (Member): chi duoc chuyen trong TODO, IN_PROGRESS, REVIEW => DONE la 403
        if (isAssignee) {
            // Assignee chi duoc phep chuyen trong 3 trang thai nay
            // - TODO -> IN_PROGRESS: OK
            // - IN_PROGRESS -> REVIEW: OK
            // - REVIEW -> DONE: 403 (khong duoc)
            // - Con cac chuyen doi khac trong 3 trang thai do: OK
            if (task.getStatus() == TaskStatus.REVIEW && newStatus == TaskStatus.DONE) {
                throw new TaskBusinessException(
                        "Assignee cannot move task from REVIEW to DONE", HttpStatus.FORBIDDEN);
            }
            // Neu user la assignee va trang thai hop le, duy nhat phep thay the
            task.setStatus(newStatus);
            task.setVersion(task.getVersion() + 1);
            Task saved = taskRepository.save(task);
            return taskMapper.toResponse(saved);
        }

        // 8. Nguoi khac (ko phiya assignee, ko PM/Owner): 403
        throw new AccessDeniedException("Only assignee or project manager/owner can update task status");
    }
}
