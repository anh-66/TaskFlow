package com.taskflow.organization.dto;

import jakarta.validation.constraints.Size;

public record UpdateOrganizationRequest(
        @Size(max = 100) String name,
        @Size(max = 500) String description) {
}
