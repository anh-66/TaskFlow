package com.taskflow.organization.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Thông tin lời mời organization cho danh sách (GET /api/v1/organizations/{id}/invitations).
 * <p>
 * Tuyệt đối KHÔNG trả {@code token} hay {@code token_hash} để tránh lộ bí mật.
 */
public record InvitationListResponse(
        UUID id,
        String email,
        String role,
        String status,
        LocalDateTime expiresAt,
        UUID invitedBy
) {
}