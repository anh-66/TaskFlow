package com.taskflow.task.dto;

import java.util.List;
import java.util.UUID;

public record OrganizationDashboardResponse(
        UUID organizationId,
        long totalProjects,
        long activeProjects,
        long archivedProjects,
        long cancelledProjects,
        long memberCount,
        List<OrganizationProjectProgressResponse> projects,
        List<MemberWorkloadResponse> memberWorkloads,
        List<OrganizationProjectProgressResponse> mostOverdueProjects) {
}
