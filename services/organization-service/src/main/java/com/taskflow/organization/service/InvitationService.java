package com.taskflow.organization.service;

import com.taskflow.organization.dto.InvitationResponse;
import com.taskflow.organization.dto.InviteMemberRequest;
import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.entity.*;
import com.taskflow.organization.exception.ResourceConflictException;
import com.taskflow.organization.exception.ResourceNotFoundException;
import com.taskflow.organization.exception.UnprocessableEntityException;
import com.taskflow.organization.repository.InvitationRepository;
import com.taskflow.organization.repository.OrganizationMemberRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
public class InvitationService {

    private static final Logger logger = LoggerFactory.getLogger(InvitationService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final InvitationRepository invitationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final OrganizationService organizationService;
    private final Clock clock;
    private final Duration tokenTtl;
    private final String baseUrl;

    public InvitationService(
            InvitationRepository invitationRepository,
            OrganizationMemberRepository memberRepository,
            OrganizationService organizationService,
            Clock clock,
            @Value("${invitation.token-ttl}") Duration tokenTtl,
            @Value("${invitation.base-url}") String baseUrl) {
        this.invitationRepository = invitationRepository;
        this.memberRepository = memberRepository;
        this.organizationService = organizationService;
        this.clock = clock;
        this.tokenTtl = tokenTtl;
        this.baseUrl = baseUrl;
    }

    // ── ORG-04: Invite Member ────────────────────────────────────────────

    @Transactional
    public InvitationResponse invite(UUID orgId, InviteMemberRequest request, UUID actorUserId) {
        Organization org = organizationService.requireActiveOrg(orgId);
        organizationService.requireOwner(orgId, actorUserId);

        String email = request.email().trim().toLowerCase(Locale.ROOT);

        OrgRole role = OrgRole.MEMBER;
        if (request.role() != null && !request.role().isBlank()) {
            try {
                role = OrgRole.valueOf(request.role().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new UnprocessableEntityException("Invalid role: " + request.role()
                        + ". Allowed values: ORGANIZATION_OWNER, MEMBER");
            }
        }

        // Check if user is already an active member (by email match in members is not possible
        // since we only store userId, so we check pending invitations instead)
        if (invitationRepository.existsByOrganizationIdAndEmailAndStatus(orgId, email, InvitationStatus.PENDING)) {
            throw new ResourceConflictException(
                    "A pending invitation already exists for " + email + " in this organization");
        }

        String rawToken = generateToken();
        LocalDateTime now = nowUtc();

        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setOrganization(org);
        invitation.setEmail(email);
        invitation.setRole(role);
        invitation.setTokenHash(hashToken(rawToken));
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setExpiresAt(now.plus(tokenTtl));
        invitation.setInvitedBy(actorUserId);
        invitation.setCreatedAt(now);
        invitationRepository.save(invitation);

        // MVP: log the invitation link instead of sending email
        String invitationLink = baseUrl + "/" + rawToken;
        logger.info("══════════════════════════════════════════════════════════════");
        logger.info("  INVITATION for {} to join organization '{}'", email, org.getName());
        logger.info("  Role: {}", role);
        logger.info("  Token: {}", rawToken);
        logger.info("  Link: {}", invitationLink);
        logger.info("  Expires at: {}", invitation.getExpiresAt());
        logger.info("══════════════════════════════════════════════════════════════");

        return InvitationResponse.from(invitation, rawToken);
    }

    // ── ORG-05: Accept Invitation ────────────────────────────────────────

    @Transactional
    public MemberResponse accept(String rawToken, UUID userId) {
        Invitation invitation = findValidInvitation(rawToken);
        Organization org = invitation.getOrganization();

        // Check if the user is already an active member
        if (memberRepository.existsByOrganizationIdAndUserIdAndStatus(
                org.getId(), userId, MemberStatus.ACTIVE)) {
            throw new ResourceConflictException("You are already a member of this organization");
        }

        // Mark invitation as accepted
        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitationRepository.save(invitation);

        // Add user as member
        OrganizationMember member = new OrganizationMember();
        member.setId(UUID.randomUUID());
        member.setOrganization(org);
        member.setUserId(userId);
        member.setRole(invitation.getRole());
        member.setStatus(MemberStatus.ACTIVE);
        member.setJoinedAt(nowUtc());
        memberRepository.save(member);

        return MemberResponse.from(member);
    }

    // ── ORG-06: Reject Invitation ────────────────────────────────────────

    @Transactional
    public void reject(String rawToken, UUID userId) {
        Invitation invitation = findValidInvitation(rawToken);
        invitation.setStatus(InvitationStatus.REJECTED);
        invitationRepository.save(invitation);
    }

    // ── Helper methods ───────────────────────────────────────────────────

    private Invitation findValidInvitation(String rawToken) {
        Invitation invitation = invitationRepository.findByTokenHash(hashToken(rawToken))
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found or invalid"));

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new UnprocessableEntityException(
                    "This invitation has already been " + invitation.getStatus().name().toLowerCase(Locale.ROOT));
        }

        if (!invitation.getExpiresAt().isAfter(nowUtc())) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
            throw new UnprocessableEntityException("This invitation has expired");
        }

        return invitation;
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
