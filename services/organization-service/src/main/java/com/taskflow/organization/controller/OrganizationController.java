package com.taskflow.organization.controller;

import com.taskflow.organization.dto.CreateOrganizationRequest;
import com.taskflow.organization.dto.CreateOrganizationResponse;
import com.taskflow.organization.dto.OrganizationResponse;
import com.taskflow.organization.dto.UpdateOrganizationRequest;
import com.taskflow.organization.dto.MemberPageResponse;
import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.dto.OrganizationPageRequest;
import com.taskflow.organization.dto.OrganizationPageResponse;
import com.taskflow.organization.dto.UpdateMemberRoleRequest;
import com.taskflow.organization.service.OrganizationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Organization management endpoints (ORG-01, ORG-02, ORG-03, ORG-07, ORG-08, ORG-09).
 *
 * <p>Every endpoint requires a valid JWT issued by Auth Service (Resource Server).
 * The actor user id is extracted from the {@code userId} claim of the access token.
 */
@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationController extends BaseController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    // ── ORG-01: Create Organization (creator is automatically added as OWNER) ──
    @PostMapping
    public ResponseEntity<CreateOrganizationResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateOrganizationRequest request) {
        UUID userId = userIdFrom(jwt);
        CreateOrganizationResponse response = organizationService.create(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ── List Organizations for the current user ──
    @GetMapping
    public OrganizationPageResponse list(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @ModelAttribute OrganizationPageRequest pageRequest) {
        return organizationService.listForUser(userIdFrom(jwt), pageRequest.getPage(), pageRequest.getSize());
    }

    // ── ORG-02: View Organization ──
    @GetMapping("/{id}")
    public OrganizationResponse getById(@AuthenticationPrincipal Jwt jwt,
                                        @PathVariable UUID id) {
        return organizationService.getById(id, userIdFrom(jwt));
    }

    // ── ORG-03: Update Organization ──
    @PatchMapping("/{id}")
    public OrganizationResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateOrganizationRequest request) {
        return organizationService.update(id, request, userIdFrom(jwt));
    }

    // ── ORG-09: View Members (any ACTIVE org member) ──
    @GetMapping("/{id}/members")
    public MemberPageResponse listMembers(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @ModelAttribute OrganizationPageRequest pageRequest) {
        return organizationService.listMembers(
                id, userIdFrom(jwt), pageRequest.getPage(), pageRequest.getSize());
    }

    // ── ORG-07: Remove Member ──
    @DeleteMapping("/{id}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal Jwt jwt,
                             @PathVariable UUID id,
                             @PathVariable("userId") UUID targetUserId) {
        organizationService.removeMember(id, targetUserId, userIdFrom(jwt));
    }

    // ── ORG-08: Manage Role ──
    @PatchMapping("/{id}/members/{userId}/role")
    public MemberResponse updateMemberRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable("userId") UUID targetUserId,
            @Valid @RequestBody UpdateMemberRoleRequest request) {
        return organizationService.updateMemberRole(id, targetUserId, request, userIdFrom(jwt));
    }
}
