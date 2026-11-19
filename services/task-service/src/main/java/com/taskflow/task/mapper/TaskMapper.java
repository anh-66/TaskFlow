package com.taskflow.task.mapper;

import com.taskflow.task.dto.TaskRequest;
import com.taskflow.task.dto.TaskResponse;
import com.taskflow.task.entity.Task;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Chuyen doi giua Task Entity va DTO. Khong tra Entity ra API.
 */
@Component
public class TaskMapper {

    public TaskResponse toResponse(Task task) {
        if (task == null) {
            return null;
        }
        return new TaskResponse(
                parseUuid(task.getId()),
                parseUuid(task.getOrganizationId()),
                parseUuid(task.getProjectId()),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                parseUuid(task.getAssigneeId()),
                parseUuid(task.getCreatedBy()),
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }

    public Task toEntity(TaskRequest request, String createdBy) {
        if (request == null) {
            return null;
        }
        return new Task(
                UUID.randomUUID().toString(),
                request.organizationId().toString(),
                request.projectId().toString(),
                request.title(),
                request.description(),
                request.status(),
                request.priority(),
                request.assigneeId() != null ? request.assigneeId().toString() : null,
                createdBy
        );
    }

    private UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return UUID.fromString(value);
    }
}