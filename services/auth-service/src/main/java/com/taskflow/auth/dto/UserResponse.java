package com.taskflow.auth.dto;

import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.PlatformRole;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String email,
        String fullName,
        boolean active,
        LocalDateTime createdAt,
        String avatarUrl,
        @Schema(description = "Platform authorization role", example = "USER")
        PlatformRole platformRole) {
    public static UserResponse from(User user) {
        String avatarUrl = null;
        if (user.getAvatar() != null && user.getAvatar().length > 0 && user.getAvatarContentType() != null) {
            avatarUrl = "data:" + user.getAvatarContentType() + ";base64,"
                    + Base64.getEncoder().encodeToString(user.getAvatar());
        }
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.isActive(), user.getCreatedAt(), avatarUrl, user.getPlatformRole());
    }
}
