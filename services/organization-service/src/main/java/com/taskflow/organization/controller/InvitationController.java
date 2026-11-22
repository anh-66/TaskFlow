package com.taskflow.organization.controller;

import com.taskflow.organization.dto.InvitationListResponse;
import com.taskflow.organization.dto.InvitationResponse;
import com.taskflow.organization.dto.InviteMemberRequest;
import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.entity.InvitationStatus;
import com.taskflow.organization.service.InvitationService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Invitation endpoints (ORG-04, ORG-05, ORG-06).
 *
 * <p>MVP: no real email is sent. The raw invitation token is returned in the 201
 * response and logged at DEBUG. Email integration can be added later.
 */
@RestController
@RequestMapping("/api/v1/organizations")
@Tag(name = "Invitations", description = "Organization invitation lifecycle")
@SecurityRequirement(name = "bearerAuth")
public class InvitationController extends BaseController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    // ── ORG-04: Invite Member ──
    @PostMapping("/{id}/invitations")
    @Operation(summary = "Invite a member", description = "Only an active organization owner can invite members.")
    public ResponseEntity<InvitationResponse> invite(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody InviteMemberRequest request) {
        UUID actorUserId = userIdFrom(jwt);
        InvitationResponse response = invitationService.invite(id, request, actorUserId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // ── ORG-05: Accept Invitation ──
    @PostMapping("/invitations/{token}/accept")
    @Operation(summary = "Accept an invitation", description = "The JWT email must match the invitation recipient.")
    public MemberResponse accept(@AuthenticationPrincipal Jwt jwt,
                                 @PathVariable String token) {
        UUID userId = userIdFrom(jwt);
        String email = jwt.getClaimAsString("email");
        return invitationService.accept(token, userId, email);
    }

    // ── ORG-06: Reject Invitation ──
    @PostMapping("/invitations/{token}/reject")
    @Operation(summary = "Reject an invitation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@AuthenticationPrincipal Jwt jwt,
                       @PathVariable String token) {
        UUID userId = userIdFrom(jwt);
        String email = jwt.getClaimAsString("email");
        invitationService.reject(token, userId, email);
    }

    // ── ORG-10: List invitations (Owner only) ──
    @GetMapping("/{id}/invitations")
    @Operation(summary = "List organization invitations",
            description = "Only organization owners can list invitations. Defaults to PENDING status.")
    public Page<InvitationListResponse> listInvitations(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Parameter(description = "Filter by status (default: PENDING)")
            @RequestParam(required = false) InvitationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        UUID actorUserId = userIdFrom(jwt);
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return invitationService.listInvitations(id, actorUserId, status, pageable);
    }

    // ── ORG-11: Revoke invitation (Owner only) ──
    @DeleteMapping("/{id}/invitations/{invitationId}")
    @Operation(summary = "Revoke a pending invitation",
            description = "Only organization owners can revoke invitations. Only PENDING invitations can be revoked.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeInvitation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable UUID invitationId) {
        UUID actorUserId = userIdFrom(jwt);
        invitationService.revokeInvitation(id, invitationId, actorUserId);
    }
}
