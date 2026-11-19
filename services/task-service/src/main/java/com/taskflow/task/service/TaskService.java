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
}
