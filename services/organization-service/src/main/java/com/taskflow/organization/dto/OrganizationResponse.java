package com.taskflow.organization.dto;

import com.taskflow.organization.entity.Organization;

import java.time.LocalDateTime;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        String name,
        String slug,
        String description,
        String status,
        UUID createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static OrganizationResponse from(Organization org) {
        return new OrganizationResponse(
                org.getId(),
                org.getName(),
                org.getSlug(),
                org.getDescription(),
                org.getStatus().name(),
                org.getCreatedBy(),
                org.getCreatedAt(),
                org.getUpdatedAt());
    }
}
