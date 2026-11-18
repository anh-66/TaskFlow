package com.taskflow.project.dto;

import java.util.UUID;

public record InternalProjectAccessResponse(
        UUID projectId,
        UUID organizationId,
        String projectStatus,
        String orgRole,
        String projectRole) {
}
