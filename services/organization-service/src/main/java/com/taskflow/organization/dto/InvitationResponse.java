package com.taskflow.organization.dto;

import com.taskflow.organization.entity.Invitation;

import java.time.LocalDateTime;
import java.util.UUID;

public record InvitationResponse(
        UUID invitationId,
        String email,
        String role,
        LocalDateTime expiresAt,
        String token) {

    public static InvitationResponse from(Invitation invitation, String rawToken) {
        return new InvitationResponse(
                invitation.getId(),
                invitation.getEmail(),
                invitation.getRole().name(),
                invitation.getExpiresAt(),
                rawToken);
    }
}
