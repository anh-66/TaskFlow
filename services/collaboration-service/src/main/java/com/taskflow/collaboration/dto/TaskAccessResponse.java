package com.taskflow.collaboration.dto;

import java.util.UUID;

public record TaskAccessResponse(
        UUID organizationId,
        String projectStatus,
        String orgRole,
        String projectRole
) {
    public boolean canManage() {
        return "ORGANIZATION_OWNER".equals(orgRole) || "PROJECT_MANAGER".equals(projectRole);
    }
}
