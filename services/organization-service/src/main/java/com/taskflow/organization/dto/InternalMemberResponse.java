package com.taskflow.organization.dto;

import com.taskflow.organization.entity.OrganizationMember;

import java.util.UUID;

public record InternalMemberResponse(
        UUID organizationId,
        UUID userId,
        String role,
        String status) {

    public static InternalMemberResponse from(OrganizationMember member) {
        return new InternalMemberResponse(
                member.getOrganization().getId(),
                member.getUserId(),
                member.getRole().name(),
                member.getStatus().name());
    }
}
