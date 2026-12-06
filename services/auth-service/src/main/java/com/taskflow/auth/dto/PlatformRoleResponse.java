package com.taskflow.auth.dto;

import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.UserStatus;

import java.util.UUID;

public record PlatformRoleResponse(UUID userId, PlatformRole platformRole, UserStatus status) {
    public static PlatformRoleResponse from(User user) {
        return new PlatformRoleResponse(user.getId(), user.getPlatformRole(), user.getStatus());
    }
}
