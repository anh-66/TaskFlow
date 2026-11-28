package com.taskflow.organization.controller;

import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.dto.ReceivedInvitationResponse;
import com.taskflow.organization.service.InvitationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/invitations")
@Tag(name = "Received invitations", description = "Invitations for the authenticated account")
@SecurityRequirement(name = "bearerAuth")
public class ReceivedInvitationController extends BaseController {

    private final InvitationService invitationService;

    public ReceivedInvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    @GetMapping("/received")
    @Operation(summary = "List pending invitations for the authenticated email")
    public List<ReceivedInvitationResponse> listReceived(
            @AuthenticationPrincipal Jwt jwt) {
        return invitationService.listReceivedInvitations(jwt.getClaimAsString("email"));
    }

    @PostMapping("/{invitationId}/accept")
    @Operation(summary = "Accept a received invitation")
    public MemberResponse accept(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID invitationId) {
        return invitationService.accept(
                invitationId, userIdFrom(jwt), jwt.getClaimAsString("email"));
    }

    @PostMapping("/{invitationId}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Reject a received invitation")
    public void reject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID invitationId) {
        invitationService.reject(
                invitationId, userIdFrom(jwt), jwt.getClaimAsString("email"));
    }
}
