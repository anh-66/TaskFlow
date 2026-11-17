package com.taskflow.organization.dto;

import com.taskflow.organization.entity.OrgRole;
import com.taskflow.organization.entity.Organization;

import java.util.UUID;

public record CreateOrganizationResponse(
        UUID id,
        String name,
        String slug,
        String description,
        String status,
        String myRole) {

    public static CreateOrganizationResponse from(Organization organization, OrgRole role) {
        return new CreateOrganizationResponse(
                organization.getId(),
                organization.getName(),
                organization.getSlug(),
                organization.getDescription(),
                organization.getStatus().name(),
                role.name());
    }
}
