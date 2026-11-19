package com.taskflow.task.service;

import com.taskflow.task.dto.TaskRequest;
import com.taskflow.task.dto.TaskResponse;
import com.taskflow.task.entity.Task;
import com.taskflow.task.mapper.TaskMapper;
import com.taskflow.task.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Nghiep vu quan ly task (MVP: tao, lay theo id).
 * Chong IDOR: kiem tra task ton tai va user co phai thanh vien hop le cua
 * organization/chuan nhan project (duoc bo sung chi tiet khi organization-service
 * va project-service da hoan chinh).
 */
@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;

    public TaskService(TaskRepository taskRepository, TaskMapper taskMapper) {
        this.taskRepository = taskRepository;
        this.taskMapper = taskMapper;
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(String taskId, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new com.taskflow.task.exception.ResourceNotFoundException(
                        "Task not found: " + taskId));
        // TODO: Them kiem tra user co phai thanh vien cua organization/chuan nhan project
        return taskMapper.toResponse(task);
    }

    @Transactional
    public TaskResponse createTask(TaskRequest request, UUID userId) {
        Task task = taskMapper.toEntity(request);
        Task saved = taskRepository.save(task);
        return taskMapper.toResponse(saved);
    }
}