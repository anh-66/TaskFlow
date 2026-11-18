package com.taskflow.project.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Request DTO cho POST /api/v1/projects/{id}/members.
 * <p>
 * {@code userId}: người dùng được thêm vào project.
 * <p>
 * {@code role}: vai trò trong project, chỉ chấp nhận:
 * {@code PROJECT_MANAGER}, {@code MEMBER}, {@code VIEWER}.
 */
public record ProjectMemberRequest(

        @NotNull(message = "userId is required")
        UUID userId,

        @NotNull(message = "role is required")
        String role
) {
}