package com.taskflow.organization.controller;

import com.taskflow.organization.dto.InternalMemberResponse;
import com.taskflow.organization.service.OrganizationService;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Internal endpoints used by other microservices (e.g. Project Service).
 *
 * <p>These endpoints use the dedicated internal-token security chain and do not
 * use user JWT authentication.
 */
@RestController
@RequestMapping("/internal/organizations")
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
    public InternalMemberResponse getMember(@PathVariable UUID orgId,
                                            @PathVariable UUID userId) {
        return organizationService.getInternalMember(orgId, userId);
    }
}
