package com.taskflow.task.controller;

import com.taskflow.task.dto.TaskAssigneeRequest;
import com.taskflow.task.dto.TaskMoveRequest;
import com.taskflow.task.dto.TaskRequest;
import com.taskflow.task.dto.TaskResponse;
import com.taskflow.task.service.TaskService;
import com.taskflow.common.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import com.taskflow.task.dto.TaskStatusRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tasks")
@Tag(name = "Tasks", description = "Task management within a project")
@SecurityRequirement(name = "bearerAuth")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping("/ping")
    @Operation(summary = "Check Task Service API")
    public String ping() {
        return "pong";
    }

    @GetMapping("/api/v1/projects/{projectId}/tasks")
    @Operation(summary = "List tasks of a project with pagination and filters")
    @ApiResponse(responseCode = "200", description = "Tasks list")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Project not found")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public org.springframework.data.domain.Page<com.taskflow.task.dto.TaskResponse> getTasksInProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String projectId,
            @RequestParam(required = false) com.taskflow.task.entity.TaskStatus status,
            @RequestParam(required = false, name = "assigneeId") java.util.UUID assigneeId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        UUID userId = CurrentUser.userId(jwt);
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size,
                org.springframework.data.domain.Sort.by("position").ascending().and(org.springframework.data.domain.Sort.by("createdAt").ascending()));
        return taskService.getTasksInProject(projectId, userId, status, assigneeId, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a task by id")
    @ApiResponse(responseCode = "200", description = "Task returned")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Task not found")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public TaskResponse getTask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id) {
        UUID userId = CurrentUser.userId(jwt);
        return taskService.getTaskById(id, userId);
    }

    @PostMapping
    @Operation(summary = "Create a new task")
    @ApiResponse(responseCode = "201", description = "Task created")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Project not found")
    @ApiResponse(responseCode = "409", description = "Conflict")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public ResponseEntity<TaskResponse> createTask(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TaskRequest request) {
        UUID userId = CurrentUser.userId(jwt);
        TaskResponse created = taskService.createTask(request, userId);
        return ResponseEntity.status(201).body(created);
    }

    @PutMapping("/{id}/assignees")
    @Operation(summary = "Replace assignees of a task (MVP: at most 1 assignee)")
    @ApiResponse(responseCode = "200", description = "Assignees updated")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Task or project not found")
    @ApiResponse(responseCode = "422", description = "Validation error – too many assignees or non-active member")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public TaskResponse replaceAssignees(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id,
            @Valid @RequestBody TaskAssigneeRequest request) {
        UUID userId = CurrentUser.userId(jwt);
        return taskService.replaceAssignees(id, request, userId);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Update task status")
    @ApiResponse(responseCode = "200", description = "Status updated")
    @ApiResponse(responseCode = "400", description = "Invalid status")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Task or project not found")
    @ApiResponse(responseCode = "409", description = "Version conflict")
    @ApiResponse(responseCode = "422", description = "Project archived")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public TaskResponse updateTaskStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id,
            @Valid @RequestBody TaskStatusRequest request) {
        UUID userId = CurrentUser.userId(jwt);
        return taskService.updateTaskStatus(id, userId, request.status(), request.version());
    }

    @PatchMapping("/{id}/move")
    @Operation(summary = "Move task (Kanban drag and drop)")
    @ApiResponse(responseCode = "200", description = "Task moved")
    @ApiResponse(responseCode = "400", description = "Invalid request")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Task not found")
    @ApiResponse(responseCode = "409", description = "Version conflict")
    @ApiResponse(responseCode = "422", description = "Project archived")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public TaskResponse moveTask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id,
            @Valid @RequestBody TaskMoveRequest request) {
        UUID userId = CurrentUser.userId(jwt);
        return taskService.moveTask(id, userId, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a task")
    @ApiResponse(responseCode = "204", description = "Task deleted")
    @ApiResponse(responseCode = "401", description = "Missing or invalid token")
    @ApiResponse(responseCode = "403", description = "Access denied")
    @ApiResponse(responseCode = "404", description = "Task not found")
    @ApiResponse(responseCode = "503", description = "Project Service unavailable")
    public ResponseEntity<Void> deleteTask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String id) {
        UUID userId = CurrentUser.userId(jwt);
        taskService.deleteTask(id, userId);
        return ResponseEntity.noContent().build();
    }
}
