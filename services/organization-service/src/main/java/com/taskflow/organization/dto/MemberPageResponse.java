package com.taskflow.organization.dto;

import com.taskflow.organization.entity.OrganizationMember;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record MemberPageResponse(
        List<MemberSummary> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public static MemberPageResponse from(Page<OrganizationMember> members) {
        return new MemberPageResponse(
                members.getContent().stream().map(MemberSummary::from).toList(),
                members.getNumber(),
                members.getSize(),
                members.getTotalElements(),
                members.getTotalPages());
    }

    // TODO: enrich with display name and email from Auth Service once an internal user lookup exists.
    public record MemberSummary(
            UUID userId,
            String role,
            String status,
            LocalDateTime joinedAt) {

        private static MemberSummary from(OrganizationMember member) {
            return new MemberSummary(
                    member.getUserId(),
                    member.getRole().name(),
                    member.getStatus().name(),
                    member.getJoinedAt());
        }
    }
}
