package com.taskflow.project.controller;

import com.taskflow.project.dto.InternalProjectAccessResponse;
import com.taskflow.project.dto.InternalProjectMemberResponse;
import com.taskflow.project.service.ProjectAccessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/projects")
@Tag(name = "Internal Project", description = "Service-to-service project membership lookup")
@SecurityRequirement(name = "internalToken")
public class InternalProjectController {

    private final ProjectAccessService projectAccessService;

    public InternalProjectController(ProjectAccessService projectAccessService) {
        this.projectAccessService = projectAccessService;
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
}
