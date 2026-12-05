package com.taskflow.task.dto;

import java.util.UUID;

public record OrganizationMemberResponse(UUID organizationId, UUID userId, String role, String status) {
}
