package com.taskflow.auth.dto;

import com.taskflow.auth.entity.AdminAuditLog;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminAuditLogResponse(
        UUID id,
        UUID adminUserId,
        String action,
        String targetType,
        UUID targetId,
        String details,
        LocalDateTime createdAt) {
    public static AdminAuditLogResponse from(AdminAuditLog log) {
        return new AdminAuditLogResponse(log.getId(), log.getAdminUserId(), log.getAction(),
                log.getTargetType(), log.getTargetId(), log.getDetails(), log.getCreatedAt());
    }
}
