package com.taskflow.task.dto;

import java.util.UUID;

/**
 * DTO phan hoi tu Project Service /internal/projects/{id}/access.
 * Khop cau truc InternalProjectAccessResponse cua project-service.
 */
public record ProjectAccessResponse(
        UUID projectId,
        UUID organizationId,
        String projectStatus,
        String orgRole,
        String projectRole
) {
}