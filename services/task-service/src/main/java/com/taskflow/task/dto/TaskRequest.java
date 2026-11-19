package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * DTO yeu cau tao cap nhat task. Khong tra Entity ra API.
 */
public record TaskRequest(
        @NotBlank(message = "project_id is required")
        @Size(max = 36, message = "project_id must be at most 36 characters")
        UUID projectId,

        @NotBlank(message = "title is required")
        @Size(max = 255, message = "title must be at most 255 characters")
        String title,

        @Size(max = 4000, message = "description must be at most 4000 characters")
        String description,

        TaskStatus status,

        TaskPriority priority,

        LocalDate startDate,

        LocalDate dueDate,

        Double position,

        String createdBy,

        // MVP: allow at most one assignee; list to keep API flexible
        java.util.List<UUID> assigneeIds
) {
}