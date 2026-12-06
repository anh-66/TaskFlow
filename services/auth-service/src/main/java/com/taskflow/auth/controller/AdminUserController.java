package com.taskflow.auth.controller;

import com.taskflow.auth.dto.AdminUserListResponse;
import com.taskflow.auth.dto.AdminUserDetailsResponse;
import com.taskflow.auth.dto.AdminUserActionResponse;
import com.taskflow.auth.dto.LockUserRequest;
import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.service.AdminUserService;
import com.taskflow.auth.service.AdminUserDetailsService;
import com.taskflow.auth.service.AdminUserMutationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@Tag(name = "Admin")
@SecurityRequirement(name = "bearerAuth")
public class AdminUserController {
    private final AdminUserService adminUserService;
    private final AdminUserDetailsService detailsService;
    private final AdminUserMutationService mutationService;

    public AdminUserController(
            AdminUserService adminUserService,
            AdminUserDetailsService detailsService,
            AdminUserMutationService mutationService) {
        this.adminUserService = adminUserService;
        this.detailsService = detailsService;
        this.mutationService = mutationService;
    }

    @GetMapping("/{id}")
    public AdminUserDetailsResponse get(@org.springframework.web.bind.annotation.PathVariable UUID id) {
        return detailsService.get(id);
    }

    @PostMapping("/{id}/lock")
    public AdminUserActionResponse lock(
            @org.springframework.web.bind.annotation.PathVariable UUID id,
            @Valid @RequestBody LockUserRequest request) {
        return mutationService.lock(currentAdminId(), id, request.reason());
    }

    @PostMapping("/{id}/unlock")
    public AdminUserActionResponse unlock(@org.springframework.web.bind.annotation.PathVariable UUID id) {
        return mutationService.unlock(currentAdminId(), id);
    }

    @GetMapping
    public Page<AdminUserListResponse> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(required = false) PlatformRole platformRole,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sort) {
        return adminUserService.list(q, status, platformRole, createdFrom, createdTo, page, size, sort);
    }

    private UUID currentAdminId() {
        Jwt jwt = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return UUID.fromString(jwt.getClaimAsString("userId"));
    }
}
