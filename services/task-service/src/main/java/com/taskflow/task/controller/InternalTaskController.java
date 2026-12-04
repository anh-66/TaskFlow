package com.taskflow.task.controller;

import com.taskflow.task.dto.ProjectAccess;
import com.taskflow.task.service.TaskAccessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Endpoint noi bo cho service-toi-service goi nhau.
 * Duoc bao ve boi InternalApiTokenFilter (X-Internal-Token), KHONG duoc expose qua Gateway.
 */
@RestController
@RequestMapping("/internal/tasks")
@Tag(name = "Internal Tasks", description = "Internal service-to-service endpoints (not exposed via Gateway)")
public class InternalTaskController {

    private final TaskAccessService taskAccessService;

    public InternalTaskController(TaskAccessService taskAccessService) {
        this.taskAccessService = taskAccessService;
    }

    @GetMapping("/ping")
    @Operation(summary = "Internal ping (requires X-Internal-Token)")
    @SecurityRequirement(name = "internalToken")
    @ApiResponse(responseCode = "200", description = "Task Service is available")
    @ApiResponse(responseCode = "401", description = "Missing or invalid X-Internal-Token")
    public String ping() {
        return "pong";
    }

    @GetMapping("/{taskId}/access")
    @Operation(summary = "Check user access to a task (requires X-Internal-Token)")
    @SecurityRequirement(name = "internalToken")
    @ApiResponse(responseCode = "200", description = "Access info returned")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Task not found")
    public ProjectAccess getTaskAccess(
            @PathVariable String taskId,
            @RequestParam UUID userId) {
        return taskAccessService.requireTaskAccess(taskId, userId);
    }
}
