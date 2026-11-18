package com.taskflow.project.dto;

import com.taskflow.project.entity.Project;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Response DTO cho project.
 * Entity KHÔNG được expose ra API, dùng DTO.
 */
public record ProjectResponse(
        UUID id,
        String name,
        String description,
        String priority,
        LocalDateTime startDate,
        LocalDateTime endDate,
        UUID organizationId,
        UUID createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String status,
        String myProjectRole
) {

    public static ProjectResponse from(Project project) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getPriority().name(),
                project.getStartDate(),
                project.getEndDate(),
                project.getOrganizationId(),
                project.getCreatedBy(),
                project.getCreatedAt(),
                project.getUpdatedAt(),
                project.getStatus().name(),
                null // myProjectRole được gán sau bởi service
        );
    }
}
