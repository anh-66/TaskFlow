package com.taskflow.project.dto;

import java.util.UUID;

/**
 * DTO trả về từ Organization Gateway (Feign) khi query thành viên của organization.
 * Không phụ thuộc vào organization-service để giữ tính independence của project-service.</p>
 */
public record OrganizationMemberInfo(
        UUID organizationId,
        UUID userId,
        String role,
        String status
) {
}
