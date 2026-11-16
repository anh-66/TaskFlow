package com.taskflow.organization.controller;

import com.taskflow.organization.dto.MemberResponse;

import java.util.UUID;
import com.taskflow.organization.service.OrganizationService;
import org.springframework.web.bind.annotation.*;

/**
 * Internal endpoints used by other microservices (e.g. Project Service).
 *
 * <p>These endpoints are placed behind the network boundary and are permitted
 * without JWT in {@link com.taskflow.organization.config.SecurityConfiguration}.
 */
@RestController
@RequestMapping("/internal/organizations")
public class InternalOrganizationController extends BaseController {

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
    @GetMapping("/{id}/members/{userId}")
    public MemberResponse getMember(@PathVariable UUID id,
                                    @PathVariable UUID userId) {
        return organizationService.getInternalMember(id, userId);
    }
}
