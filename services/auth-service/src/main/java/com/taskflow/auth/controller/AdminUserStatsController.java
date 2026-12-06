package com.taskflow.auth.controller;

import com.taskflow.auth.dto.AdminUserStatsResponse;
import com.taskflow.auth.service.AdminUserStatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/admin/stats/users")
@Tag(name = "Admin")
@SecurityRequirement(name = "bearerAuth")
public class AdminUserStatsController {
    private final AdminUserStatsService statsService;

    public AdminUserStatsController(AdminUserStatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping
    public AdminUserStatsResponse get(@RequestParam(defaultValue = "30") int days) {
        return statsService.get(days);
    }
}
