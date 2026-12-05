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
                parseUuid(task.getProjectId()),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                task.getStartDate(),
                task.getDueDate(),
                task.getPosition(),
                parseUuid(task.getCreatedBy()),
                task.getCreatedAt(),
                task.getUpdatedAt(),
                task.getCompletedAt(),
                task.getVersion(),
                task.getAssignees().stream()
                        .map(com.taskflow.task.entity.TaskAssignee::getUserId)
                        .map(UUID::fromString)
                        .toList()
        );
    }

    public com.taskflow.task.dto.BoardTaskResponse toBoardTaskResponse(Task task) {
        if (task == null) {
            return null;
        }
        return new com.taskflow.task.dto.BoardTaskResponse(
                parseUuid(task.getId()),
                task.getTitle(),
                task.getPriority(),
                task.getDueDate(),
                task.getAssignees() != null
                        ? task.getAssignees().stream()
                                .map(com.taskflow.task.entity.TaskAssignee::getUserId)
                                .map(UUID::fromString)
                                .toList()
                        : java.util.List.of(),
                task.getVersion()
        );
    }

    public Task toEntity(TaskRequest request) {
        if (request == null) {
            return null;
        }
        return new Task(
                UUID.randomUUID().toString(),
                request.projectId().toString(),
                request.title(),
                request.description(),
                request.status(),
                request.priority(),
                request.startDate(),
                request.dueDate(),
                request.position(),
                request.createdBy()
        );
    }

    private UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return UUID.fromString(value);
    }
}
