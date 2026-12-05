package com.taskflow.task.controller;

import com.taskflow.common.security.CurrentUser;
import com.taskflow.task.dto.TaskResponse;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/tasks")
@Tag(name = "Project Tasks", description = "Paginated tasks within a project")
@SecurityRequirement(name = "bearerAuth")
public class ProjectTasksController {

    private final TaskService taskService;

    public ProjectTasksController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    @Operation(summary = "List tasks of a project with pagination and filters")
    @ApiResponse(responseCode = "200", description = "Tasks list")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Project not found")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public Page<TaskResponse> getTasksInProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String projectId,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false, name = "assigneeId") UUID assigneeId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        UUID userId = CurrentUser.userId(jwt);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by("position").ascending().and(Sort.by("createdAt").ascending())
        );
        return taskService.getTasksInProject(projectId, userId, status, assigneeId, pageable);
    }
}
