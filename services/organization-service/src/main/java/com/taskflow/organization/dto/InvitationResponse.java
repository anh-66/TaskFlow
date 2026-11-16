package com.taskflow.organization.dto;

import com.taskflow.organization.entity.Invitation;

import java.time.LocalDateTime;
import java.util.UUID;

public record InvitationResponse(
        UUID id,
        UUID organizationId,
        String email,
        String role,
        String status,
        LocalDateTime expiresAt,
        UUID invitedBy,
        LocalDateTime createdAt,
        String invitationToken) {

    public static InvitationResponse from(Invitation inv, String rawToken) {
        return new InvitationResponse(
                inv.getId(),
                inv.getOrganization().getId(),
                inv.getEmail(),
                inv.getRole().name(),
                inv.getStatus().name(),
                inv.getExpiresAt(),
                inv.getInvitedBy(),
                inv.getCreatedAt(),
                rawToken);
    }

    public static InvitationResponse from(Invitation inv) {
        return from(inv, null);
    }
}
