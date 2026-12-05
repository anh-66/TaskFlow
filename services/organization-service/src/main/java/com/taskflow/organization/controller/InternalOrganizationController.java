package com.taskflow.organization.controller;

import com.taskflow.organization.dto.InternalMemberResponse;
import com.taskflow.organization.service.OrganizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.List;

/**
 * Internal endpoints used by other microservices (e.g. Project Service).
 *
 * <p>These endpoints use the dedicated internal-token security chain and do not
 * use user JWT authentication.
 */
@RestController
@RequestMapping("/internal/organizations")
@Tag(name = "Internal Organization", description = "Service-to-service organization membership lookup")
@SecurityRequirement(name = "internalToken")
public class InternalOrganizationController {

    private final OrganizationService organizationService;

    public InternalOrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    /**
     * Check whether a user is an active member of an organization.
     *
     * @return the membership record (including role) if the user is an active member,
     *         otherwise 404 Not Found.
     */
    @GetMapping("/{orgId}/members/{userId}")
    @Operation(summary = "Check active organization membership", description = "Returns 404 unless the user is active.")
    public InternalMemberResponse getMember(@PathVariable UUID orgId,
                                            @PathVariable UUID userId) {
        return organizationService.getInternalMember(orgId, userId);
    }

    @GetMapping("/{orgId}/members")
    @Operation(summary = "List active organization members for an internal dashboard")
    public List<InternalMemberResponse> getMembers(@PathVariable UUID orgId) {
        return organizationService.getInternalMembers(orgId);
    }

    @GetMapping("/members/shared")
    @Operation(summary = "Check whether two users share an active organization")
    public boolean shareActiveOrganization(
            @RequestParam UUID firstUserId,
            @RequestParam UUID secondUserId) {
        return organizationService.shareActiveOrganization(firstUserId, secondUserId);
    }
}
