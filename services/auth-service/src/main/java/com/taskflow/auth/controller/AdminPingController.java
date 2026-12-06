package com.taskflow.auth.controller;

import com.taskflow.auth.dto.AdminPingResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin")
@SecurityRequirement(name = "bearerAuth")
public class AdminPingController {
    @GetMapping("/ping")
    public AdminPingResponse ping() {
        return new AdminPingResponse("ok");
    }
}
