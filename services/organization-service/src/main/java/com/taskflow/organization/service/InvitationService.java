package com.taskflow.organization.service;

import com.taskflow.organization.dto.InvitationListResponse;
import com.taskflow.organization.dto.InvitationResponse;
import com.taskflow.organization.dto.InviteMemberRequest;
import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.dto.ReceivedInvitationResponse;
import com.taskflow.organization.entity.*;
import com.taskflow.organization.exception.AccessDeniedException;
import com.taskflow.organization.exception.ResourceConflictException;
import com.taskflow.organization.exception.ResourceNotFoundException;
import com.taskflow.organization.exception.UnprocessableEntityException;
import com.taskflow.organization.repository.InvitationRepository;
import com.taskflow.organization.repository.OrganizationMemberRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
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
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class InvitationService {

    private static final Logger logger = LoggerFactory.getLogger(InvitationService.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final InvitationRepository invitationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final OrgAccessService orgAccessService;
    private final Clock clock;
    private final Duration tokenTtl;

    @Value("${invitation.expiry-scan-cron:0 0 * * * *}")
    private String expiryScanCron;

    public InvitationService(
            InvitationRepository invitationRepository,
            OrganizationMemberRepository memberRepository,
            OrgAccessService orgAccessService,
            Clock clock,
            @Value("${invitation.token-ttl}") Duration tokenTtl) {
        this.invitationRepository = invitationRepository;
        this.memberRepository = memberRepository;
        this.orgAccessService = orgAccessService;
        this.clock = clock;
        this.tokenTtl = tokenTtl;
    }

    // ── ORG-04: Invite Member ────────────────────────────────────────────

    @Transactional
    public InvitationResponse invite(UUID orgId, InviteMemberRequest request, UUID actorUserId) {
        Organization org = orgAccessService.requireOwner(orgId, actorUserId).getOrganization();

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        OrgRole role = parseInvitableRole(request.role());
        LocalDateTime now = nowUtc();

        if (invitationRepository.existsByOrganizationIdAndEmailAndStatusAndExpiresAtAfter(
                orgId, email, InvitationStatus.PENDING, now)) {
            throw new ResourceConflictException(
                    "A pending invitation already exists for this email in this organization");
        }

        // TODO: when Auth Service exposes an internal email lookup, reject 409 if that user
        // is already an ACTIVE member of this organization. Org Service only stores userId.

        String rawToken = generateToken();

        Invitation invitation = new Invitation();
        invitation.setOrganization(org);
        invitation.setEmail(email);
        invitation.setRole(role);
        invitation.setTokenHash(hashToken(rawToken));
        invitation.setStatus(InvitationStatus.PENDING);
        invitation.setExpiresAt(now.plus(tokenTtl));
        invitation.setInvitedBy(actorUserId);
        invitation.setCreatedAt(now);
        invitationRepository.save(invitation);

        // TODO: replace DEBUG token logging with email delivery.
        logger.debug("Invitation created for {} in org {}; token={}", email, org.getId(), rawToken);

        return InvitationResponse.from(invitation, rawToken);
    }

    // ── ORG-05: Accept Invitation ────────────────────────────────────────
    @Transactional
    public MemberResponse accept(String rawToken, UUID userId, String email) {
        return acceptInvitation(findValidInvitation(rawToken), userId, email);
    }

    @Transactional
    public MemberResponse accept(UUID invitationId, UUID userId, String email) {
        return acceptInvitation(findValidInvitation(invitationId), userId, email);
    }

    private MemberResponse acceptInvitation(Invitation invitation, UUID userId, String email) {
        requireRecipientEmail(invitation, email);
        Organization org = invitation.getOrganization();
        // Kiểm tra thành viên đã tồn tại trong tổ chức (bất kỳ trạng thái nào).
        OrganizationMember existing = memberRepository.findByOrganization_IdAndUserId(org.getId(), userId)
                .orElse(null);

        OrganizationMember member;
        if (existing != null) {
            if (existing.getStatus() == MemberStatus.ACTIVE) {
                throw new ResourceConflictException("You are already a member of this organization");
            }
            // Bản ghi REMOVED: kích hoạt lại thay vì tạo mới (tránh vi phạm unique constraint).
            existing.setStatus(MemberStatus.ACTIVE);
            existing.setRole(invitation.getRole());
            existing.setJoinedAt(nowUtc());
            member = memberRepository.save(existing);
        } else {
            // Tạo thành viên mới.
            member = new OrganizationMember();
            member.setOrganization(org);
            member.setUserId(userId);
            member.setRole(invitation.getRole());
            member.setStatus(MemberStatus.ACTIVE);
            member.setJoinedAt(nowUtc());
            try {
                member = memberRepository.save(member);
            } catch (DataIntegrityViolationException ex) {
                // Hai request đồng thời: unique constraint (organization_id, user_id) đã bị vi phạm
                // bởi request kia. Xem như người dùng đã là thành viên.
                throw new ResourceConflictException("You are already a member of this organization");
            }
        }

        // Đánh dấu lời mời là ACCEPTED.
        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitationRepository.save(invitation);

        return MemberResponse.from(member);
    }

    // ── ORG-06: Reject Invitation ────────────────────────────────────────
    @Transactional
    public void reject(String rawToken, UUID userId, String email) {
        rejectInvitation(findValidInvitation(rawToken), email);
    }

    @Transactional
    public void reject(UUID invitationId, UUID userId, String email) {
        rejectInvitation(findValidInvitation(invitationId), email);
    }

    private void rejectInvitation(Invitation invitation, String email) {
        requireRecipientEmail(invitation, email);
        invitation.setStatus(InvitationStatus.REJECTED);
        invitationRepository.save(invitation);
    }

    @Transactional(readOnly = true)
    public List<ReceivedInvitationResponse> listReceivedInvitations(String email) {
        if (email == null || email.isBlank()) {
            throw new AccessDeniedException("An account email is required to view invitations");
        }
        return invitationRepository
                .findByEmailIgnoreCaseAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                        email.trim(), InvitationStatus.PENDING, nowUtc())
                .stream()
                .map(ReceivedInvitationResponse::from)
                .toList();
    }

    // ── ORG-10: List invitations (Owner only) ────────────────────────────
    @Transactional(readOnly = true)
    public Page<InvitationListResponse> listInvitations(
            UUID orgId, UUID actorUserId, InvitationStatus status, Pageable pageable) {
        // Chỉ Owner mới được xem danh sách lời mời
        orgAccessService.requireOwner(orgId, actorUserId);

        InvitationStatus filterStatus = status != null ? status : InvitationStatus.PENDING;
        Page<Invitation> invitations = invitationRepository.findByOrganizationIdAndStatus(
                orgId, filterStatus, pageable);

        return invitations.map(invitation -> new InvitationListResponse(
                invitation.getId(),
                invitation.getEmail(),
                invitation.getRole().name(),
                invitation.getStatus().name(),
                invitation.getExpiresAt(),
                invitation.getInvitedBy()));
    }

    // ── ORG-11: Revoke invitation (Owner only) ───────────────────────────
    @Transactional
    public void revokeInvitation(UUID orgId, UUID invitationId, UUID actorUserId) {
        // Chỉ Owner mới được thu hồi lời mời
        orgAccessService.requireOwner(orgId, actorUserId);

        Invitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        // Chống IDOR: lời mời phải thuộc organization này
        if (!invitation.getOrganization().getId().equals(orgId)) {
            throw new ResourceNotFoundException("Invitation not found in this organization");
        }

        // Chỉ có thể thu hồi lời mời đang PENDING
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new UnprocessableEntityException(
                    "Only pending invitations can be revoked (current: " + invitation.getStatus() + ")");
        }

        invitation.setStatus(InvitationStatus.REVOKED);
        invitationRepository.save(invitation);
    }

    /**
     * Chạy định kỳ theo cron cấu hình để đánh dấu EXPIRED cho các lời mời PENDING đã quá hạn.
     * Chu kỳ mặc định là mỗi giờ (0 0 * * * *), có thể override qua env INVITATION_EXPIRY_SCAN_CRON.
     */
    @Scheduled(cron = "${invitation.expiry-scan-cron:0 0 * * * *}")
    @Transactional
    public void markExpiredInvitations() {
        int count = invitationRepository.markExpiredInvitations(nowUtc());
        if (count > 0) {
            logger.info("Marked {} invitations as expired", count);
        }
    }

    // ── Helper methods ───────────────────────────────────────────────────

    private Invitation findValidInvitation(String rawToken) {
        Invitation invitation = invitationRepository.findByTokenHash(hashToken(rawToken))
                .orElseThrow(() -> new UnprocessableEntityException("Invitation not found or invalid"));

        validatePendingInvitation(invitation);
        return invitation;
    }

    private Invitation findValidInvitation(UUID invitationId) {
        Invitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        validatePendingInvitation(invitation);
        return invitation;
    }

    private void validatePendingInvitation(Invitation invitation) {
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new UnprocessableEntityException(
                    "This invitation has already been " + invitation.getStatus().name().toLowerCase(Locale.ROOT));
        }

        if (!invitation.getExpiresAt().isAfter(nowUtc())) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
            throw new UnprocessableEntityException("This invitation has expired");
        }
    }

    private void requireRecipientEmail(Invitation invitation, String email) {
        String invitedEmail = invitation.getEmail().trim().toLowerCase(Locale.ROOT);
        String claimEmail = (email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
        if (!invitedEmail.equals(claimEmail)) {
            throw new AccessDeniedException("This invitation was not sent to your email address");
        }
    }

    private static OrgRole parseInvitableRole(String rawRole) {
        OrgRole role;
        try {
            role = OrgRole.valueOf(rawRole.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new UnprocessableEntityException(
                    "Invalid role: " + rawRole + ". MVP allows only MEMBER");
        }
        if (role != OrgRole.MEMBER) {
            throw new UnprocessableEntityException("MVP does not allow inviting additional organization owners");
        }
        return role;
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
