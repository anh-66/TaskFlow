package com.taskflow.organization.dto;

import com.taskflow.organization.entity.OrganizationMember;

import java.time.LocalDateTime;
import java.util.UUID;

public record MemberResponse(
        UUID id,
        UUID organizationId,
        UUID userId,
        String role,
        String status,
        LocalDateTime joinedAt) {

    public static MemberResponse from(OrganizationMember member) {
        return new MemberResponse(
                member.getId(),
                member.getOrganization().getId(),
                member.getUserId(),
                member.getRole().name(),
                member.getStatus().name(),
                member.getJoinedAt());
    }
}
