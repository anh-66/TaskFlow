package com.taskflow.project.controller;

import com.taskflow.project.dto.InternalProjectAccessResponse;
import com.taskflow.project.dto.InternalProjectMemberResponse;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.service.ProjectAccessService;
import com.taskflow.project.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/internal/projects")
@Tag(name = "Internal Project", description = "Service-to-service project membership lookup")
@SecurityRequirement(name = "internalToken")
public class InternalProjectController {

    private final ProjectAccessService projectAccessService;
    private final ProjectService projectService;

    public InternalProjectController(ProjectAccessService projectAccessService, ProjectService projectService) {
        this.projectAccessService = projectAccessService;
        this.projectService = projectService;
    }

    @GetMapping("/{projectId}/access")
    @Operation(summary = "Get project and membership roles for a user")
    public InternalProjectAccessResponse getAccess(
            @PathVariable UUID projectId,
            @RequestParam UUID userId) {
        return projectAccessService.getInternalProjectAccess(projectId, userId);
    }

    @GetMapping("/{projectId}/members/{userId}")
    @Operation(summary = "Get an active project member")
    public InternalProjectMemberResponse getMember(
            @PathVariable UUID projectId,
            @PathVariable UUID userId) {
        return projectAccessService.getInternalProjectMember(projectId, userId);
    }

    @GetMapping("/{projectId}")
    @Operation(summary = "Get project metadata for an internal dashboard")
    public ProjectResponse getProject(@PathVariable UUID projectId) {
        return projectService.getInternalProject(projectId);
    }

    @GetMapping("/organizations/{organizationId}/projects")
    @Operation(summary = "List all projects in an organization for an internal dashboard")
    public List<ProjectResponse> getProjectsByOrganization(@PathVariable UUID organizationId) {
        return projectService.getInternalProjectsByOrganization(organizationId);
    }

    @GetMapping("/{projectId}/members")
    @Operation(summary = "List active project members for an internal dashboard")
    public List<InternalProjectMemberResponse> getProjectMembers(@PathVariable UUID projectId) {
        return projectService.getInternalProjectMembers(projectId);
    }
}
