package com.taskflow.organization.dto;

import com.taskflow.organization.entity.Invitation;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReceivedInvitationResponse(
        UUID id,
        UUID organizationId,
        String organizationName,
        String email,
        String role,
        LocalDateTime expiresAt,
        LocalDateTime createdAt,
        UUID invitedBy
) {
    public static ReceivedInvitationResponse from(Invitation invitation) {
        return new ReceivedInvitationResponse(
                invitation.getId(),
                invitation.getOrganization().getId(),
                invitation.getOrganization().getName(),
                invitation.getEmail(),
                invitation.getRole().name(),
                invitation.getExpiresAt(),
                invitation.getCreatedAt(),
                invitation.getInvitedBy());
    }
}
