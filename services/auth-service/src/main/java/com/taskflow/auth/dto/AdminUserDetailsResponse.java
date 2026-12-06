package com.taskflow.auth.dto;

import com.taskflow.auth.entity.User;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminUserDetailsResponse(
        UUID id,
        String email,
        String displayName,
        String status,
        String platformRole,
        LocalDateTime createdAt,
        LocalDateTime lastLoginAt,
        LocalDateTime lockedAt,
        String lockedReason,
        long activeRefreshTokenCount) {
    public static AdminUserDetailsResponse from(User user, long activeRefreshTokenCount) {
        return new AdminUserDetailsResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.getStatus().name(), user.getPlatformRole().name(), user.getCreatedAt(),
                user.getLastLoginAt(), user.getLockedAt(), user.getLockedReason(), activeRefreshTokenCount);
    }
}
