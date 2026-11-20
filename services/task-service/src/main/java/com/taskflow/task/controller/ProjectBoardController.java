package com.taskflow.task.controller;

import com.taskflow.common.security.CurrentUser;
import com.taskflow.task.dto.BoardResponse;
import com.taskflow.task.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
@RequestMapping("/api/v1/projects/{projectId}/board")
@Tag(name = "Board", description = "Kanban board for a project")
@SecurityRequirement(name = "bearerAuth")
public class ProjectBoardController {

    private final TaskService taskService;

    public ProjectBoardController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping
    @Operation(summary = "Get project kanban board")
    @ApiResponse(responseCode = "200", description = "Board returned")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Project not found")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public BoardResponse getBoard(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String projectId) {
        UUID userId = CurrentUser.userId(jwt);
        return taskService.getProjectBoard(projectId, userId);
    }
}
