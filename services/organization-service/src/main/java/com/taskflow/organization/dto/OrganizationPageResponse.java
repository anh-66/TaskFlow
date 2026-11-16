package com.taskflow.organization.dto;

import com.taskflow.organization.entity.OrganizationMember;
import org.springframework.data.domain.Page;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record OrganizationPageResponse(
        List<OrganizationSummary> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {

    public static OrganizationPageResponse from(Page<OrganizationMember> memberships) {
        return new OrganizationPageResponse(
                memberships.getContent().stream().map(OrganizationSummary::from).toList(),
                memberships.getNumber(),
                memberships.getSize(),
                memberships.getTotalElements(),
                memberships.getTotalPages());
    }

    public record OrganizationSummary(
            UUID id,
            String name,
            String slug,
            String description,
            String status,
            UUID createdBy,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            String myRole) {

        private static OrganizationSummary from(OrganizationMember membership) {
            var organization = membership.getOrganization();
            return new OrganizationSummary(
                    organization.getId(),
                    organization.getName(),
                    organization.getSlug(),
                    organization.getDescription(),
                    organization.getStatus().name(),
                    organization.getCreatedBy(),
                    organization.getCreatedAt(),
                    organization.getUpdatedAt(),
                    membership.getRole().name());
        }
    }
}
