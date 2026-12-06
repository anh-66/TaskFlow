package com.taskflow.organization.controller;

import com.taskflow.organization.dto.CreateOrganizationRequest;
import com.taskflow.organization.dto.CreateOrganizationResponse;
import com.taskflow.organization.dto.DeleteOrganizationRequest;
import com.taskflow.organization.dto.OrganizationResponse;
import com.taskflow.organization.dto.UpdateOrganizationRequest;
import com.taskflow.organization.dto.MemberPageResponse;
import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.dto.OrganizationPageRequest;
import com.taskflow.organization.dto.OrganizationPageResponse;
import com.taskflow.organization.dto.UpdateMemberRoleRequest;
import com.taskflow.organization.service.OrganizationService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Organizations", description = "Organization and membership management")
@SecurityRequirement(name = "bearerAuth")
public class OrganizationController extends BaseController {

    private final OrganizationService organizationService;

    public OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    // ── ORG-01: Create Organization (creator is automatically added as OWNER) ──
    @PostMapping
    @Operation(summary = "Create an organization", description = "The authenticated user becomes its first owner.")
    public ResponseEntity<CreateOrganizationResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateOrganizationRequest request) {
        UUID userId = userIdFrom(jwt);
        CreateOrganizationResponse response = organizationService.create(request, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ── List Organizations for the current user ──
    @GetMapping
    @Operation(summary = "List organizations for the current user")
    public OrganizationPageResponse list(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @ModelAttribute OrganizationPageRequest pageRequest) {
        return organizationService.listForUser(userIdFrom(jwt), pageRequest.getPage(), pageRequest.getSize());
    }

    // ── ORG-02: View Organization ──
    @GetMapping("/{id}")
    @Operation(summary = "Get an organization", description = "Only active organization members may view it.")
    public OrganizationResponse getById(@AuthenticationPrincipal Jwt jwt,
                                        @PathVariable UUID id) {
        return organizationService.getById(id, userIdFrom(jwt));
    }

    // ── ORG-03: Update Organization ──
    @PatchMapping("/{id}")
    @Operation(summary = "Update an organization", description = "Requires an active organization owner.")
    public OrganizationResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateOrganizationRequest request) {
        return organizationService.update(id, request, userIdFrom(jwt));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an organization", description = "Requires organization owner and account password verification.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody DeleteOrganizationRequest request) {
        organizationService.deleteOrganization(id, userIdFrom(jwt), jwt.getTokenValue(), request.password());
    }

    // ── ORG-09: View Members (any ACTIVE org member) ──
    @GetMapping("/{id}/members")
    @Operation(summary = "List active organization members")
    public MemberPageResponse listMembers(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @ModelAttribute OrganizationPageRequest pageRequest) {
        return organizationService.listMembers(
                id, userIdFrom(jwt), pageRequest.getPage(), pageRequest.getSize());
    }

    // ── ORG-07: Remove Member ──
    @DeleteMapping("/{id}/members/{userId}")
    @Operation(summary = "Remove an organization member", description = "Soft removes the member; requires an owner.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal Jwt jwt,
                             @PathVariable UUID id,
                             @PathVariable("userId") UUID targetUserId) {
        organizationService.removeMember(id, targetUserId, userIdFrom(jwt));
    }

    // ── ORG-08: Manage Role ──
    @PatchMapping("/{id}/members/{userId}")
    @Operation(summary = "Change a member role", description = "Requires an owner; the last owner cannot be demoted.")
    public MemberResponse updateMemberRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable("userId") UUID targetUserId,
            @Valid @RequestBody UpdateMemberRoleRequest request) {
        return organizationService.updateMemberRole(id, targetUserId, request, userIdFrom(jwt));
    }
}
