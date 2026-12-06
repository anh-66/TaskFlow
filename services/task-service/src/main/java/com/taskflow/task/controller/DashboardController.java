package com.taskflow.task.controller;

import com.taskflow.task.dto.OrganizationDashboardResponse;
import com.taskflow.task.dto.PersonalDashboardResponse;
import com.taskflow.task.dto.ProjectDashboardResponse;
import com.taskflow.common.security.CurrentUser;
import com.taskflow.task.service.TaskDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Dashboards", description = "Aggregated project, personal, and organization task statistics")
@SecurityRequirement(name = "bearerAuth")
public class DashboardController {

    private final TaskDashboardService dashboardService;

    public DashboardController(TaskDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/me/dashboard")
    @Operation(summary = "Get the current user's assigned task dashboard")
    public PersonalDashboardResponse getPersonalDashboard(@AuthenticationPrincipal Jwt jwt) {
        return dashboardService.getPersonalDashboard(CurrentUser.userId(jwt));
    }

    @GetMapping("/projects/{projectId}/dashboard")
    @Operation(summary = "Get aggregated statistics for a project")
    public ProjectDashboardResponse getProjectDashboard(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId) {
        return dashboardService.getProjectDashboard(projectId, CurrentUser.userId(jwt));
    }

    @GetMapping("/organizations/{organizationId}/dashboard")
    @Operation(summary = "Get organization-wide statistics (organization owner only)")
    public OrganizationDashboardResponse getOrganizationDashboard(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID organizationId) {
        return dashboardService.getOrganizationDashboard(organizationId, CurrentUser.userId(jwt));
    }
}
