package com.taskflow.project.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Response DTO cho project member (dùng cho GET /{id}/members và response của các endpoint
 * thêm/sửa/xóa member).
 * <p>
 * Thông tin trả về: userId, role, status, joinedAt.
 * <p>
 * Lý do không expose ProjectMember entity: entity chứa các field cấu trúc DB,
 * response DTO tách biệt để bảo mật và dễ maintain.
 */
public record ProjectMemberResponse(
        UUID userId,
        String role,
        String status,
        LocalDateTime joinedAt
) {
}