package com.taskflow.task.controller;

import com.taskflow.common.security.CurrentUser;
import com.taskflow.task.dto.TaskStatusHistoryResponse;
import com.taskflow.task.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/history")
@Tag(name = "Project History", description = "Task status change history for a project")
@SecurityRequirement(name = "bearerAuth")
public class ProjectHistoryController {

    private final TaskService taskService;

    public ProjectHistoryController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    @Operation(summary = "Get task status change history of a project")
    @ApiResponse(responseCode = "200", description = "History returned")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Project not found")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public Page<TaskStatusHistoryResponse> getProjectHistory(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String projectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        UUID userId = CurrentUser.userId(jwt);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        return taskService.getProjectTaskHistory(projectId, userId, pageable);
    }
}
