package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * DTO yeu cau tao cap nhat task. Khong tra Entity ra API.
 */
public record TaskRequest(
        @NotBlank(message = "organization_id is required")
        @Size(max = 36, message = "organization_id must be at most 36 characters")
        UUID organizationId,

        @NotBlank(message = "project_id is required")
        @Size(max = 36, message = "project_id must be at most 36 characters")
        UUID projectId,

        @NotBlank(message = "title is required")
        @Size(max = 200, message = "title must be at most 200 characters")
        String title,

        @Size(max = 4000, message = "description must be at most 4000 characters")
        String description,

        TaskStatus status,

        @Size(max = 20, message = "priority must be at most 20 characters")
        String priority,

        UUID assigneeId
) {
}