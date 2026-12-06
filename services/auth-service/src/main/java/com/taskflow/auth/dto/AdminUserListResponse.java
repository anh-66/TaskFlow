package com.taskflow.auth.dto;

import com.taskflow.auth.entity.User;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminUserListResponse(
        UUID id,
        String email,
        String displayName,
        String status,
        String platformRole,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt) {
    public static AdminUserListResponse from(User user) {
        return new AdminUserListResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.getStatus().name(), user.getPlatformRole().name(), user.getCreatedAt(), user.getLastLoginAt());
    }
}
