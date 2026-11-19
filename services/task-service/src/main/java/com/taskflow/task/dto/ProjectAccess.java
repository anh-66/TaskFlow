package com.taskflow.task.dto;

import java.util.UUID;

/**
 * Ket qua kiem tra truy cap project (tra ve boi TaskAccessService).
 * Khong chua projectId vi da biet truoc.
 */
public record ProjectAccess(
        UUID organizationId,
        String projectStatus,
        String orgRole,
        String projectRole
) {
}