package com.taskflow.task.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint noi bo cho service-toi-service goi nhau.
 * Duoc bao ve boi InternalApiTokenFilter (X-Internal-Token), KHONG duoc expose qua Gateway.
 */
@RestController
@RequestMapping("/internal/tasks")
@Tag(name = "Internal Tasks", description = "Internal service-to-service endpoints (not exposed via Gateway)")
public class InternalTaskController {

    @GetMapping("/ping")
    @Operation(summary = "Internal ping (requires X-Internal-Token)")
    @SecurityRequirement(name = "internalToken")
    @ApiResponse(responseCode = "200", description = "Task Service is available")
    @ApiResponse(responseCode = "401", description = "Missing or invalid X-Internal-Token")
    public String ping() {
        return "pong";
    }
}
