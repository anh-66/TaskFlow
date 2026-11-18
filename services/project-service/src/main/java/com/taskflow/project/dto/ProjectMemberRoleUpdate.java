package com.taskflow.project.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO cho PATCH /api/v1/projects/{id}/members/{userId}
 * <p>
 * Thay đổi vai trò của thành viên trong project.
 * <p>
 * role: PROJECT_MANAGER, MEMBER, VIEWER.
 */
public record ProjectMemberRoleUpdate(

        @NotBlank(message = "role is required")
        String role
) {
}