package com.taskflow.task.dto;

import java.util.UUID;

/**
 * DTO phan hoi tu Project Service /internal/projects/{id}/members/{userId}.
 * Khop cau truc InternalProjectMemberResponse cua project-service.
 */
public record ProjectMemberResponse(
        UUID userId,
        String role
) {
}