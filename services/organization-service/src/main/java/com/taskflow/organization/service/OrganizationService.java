package com.taskflow.organization.service;

import com.taskflow.organization.dto.*;
import com.taskflow.organization.entity.*;
import com.taskflow.organization.exception.LastOwnerException;
import com.taskflow.organization.exception.ResourceConflictException;
import com.taskflow.organization.exception.ResourceNotFoundException;
import com.taskflow.organization.exception.UnprocessableEntityException;
import com.taskflow.organization.repository.OrganizationMemberRepository;
import com.taskflow.organization.repository.OrganizationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final OrgAccessService orgAccessService;
    private final Clock clock;
    private final RestClient authRestClient;

    public OrganizationService(
            OrganizationRepository organizationRepository,
            OrganizationMemberRepository memberRepository,
            OrgAccessService orgAccessService,
            Clock clock,
            @Value("${auth-service.url:http://localhost:8081}") String authServiceUrl) {
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
        this.orgAccessService = orgAccessService;
        this.clock = clock;
        this.authRestClient = RestClient.builder().baseUrl(authServiceUrl).build();
    }

    // ── ORG-01: Create Organization ──────────────────────────────────────

    @Transactional
    public CreateOrganizationResponse create(CreateOrganizationRequest request, UUID userId) {
        String slug = generateSlug(request.name());
        LocalDateTime now = nowUtc();

        Organization org = new Organization();
        org.setName(request.name().trim());
        org.setSlug(slug);
        org.setDescription(trimOrNull(request.description()));
        org.setStatus(OrganizationStatus.ACTIVE);
        org.setCreatedBy(userId);
        org.setCreatedAt(now);
        org.setUpdatedAt(now);
        organizationRepository.save(org);

        // A creator immediately receives organization owner access in the same transaction.
        OrganizationMember owner = new OrganizationMember();
        owner.setOrganization(org);
        owner.setUserId(userId);
        owner.setRole(OrgRole.ORGANIZATION_OWNER);
        owner.setStatus(MemberStatus.ACTIVE);
        owner.setJoinedAt(now);
        memberRepository.save(owner);

        return CreateOrganizationResponse.from(org, owner.getRole());
    }

    // ── ORG-02: View Organization ────────────────────────────────────────

    @Transactional(readOnly = true)
    public OrganizationResponse getById(UUID orgId, UUID userId) {
        Organization org = orgAccessService.requireMember(orgId, userId).getOrganization();
        return OrganizationResponse.from(org);
    }

    // ── List Organizations for current user ──────────────────────────────

    @Transactional(readOnly = true)
    public OrganizationPageResponse listForUser(UUID userId, int page, int size) {
        Page<OrganizationMember> memberships = memberRepository.findActiveMembershipsForUser(
                userId,
                MemberStatus.ACTIVE,
                OrganizationStatus.ACTIVE,
                PageRequest.of(page, size));
        return OrganizationPageResponse.from(memberships);
    }

    // ── ORG-03: Update Organization ──────────────────────────────────────

    @Transactional
    public OrganizationResponse update(UUID orgId, UpdateOrganizationRequest request, UUID userId) {
        Organization org = orgAccessService.requireOwner(orgId, userId).getOrganization();

        if (request.name() != null && !request.name().isBlank()) {
            org.setName(request.name().trim());
        }
        if (request.description() != null) {
            org.setDescription(request.description().isBlank() ? null : request.description().trim());
        }
        org.setUpdatedAt(nowUtc());
        return OrganizationResponse.from(organizationRepository.save(org));
    }

    @Transactional
    public void deleteOrganization(UUID orgId, UUID userId, String bearerToken, String password) {
        Organization org = orgAccessService.requireOwner(orgId, userId).getOrganization();

        VerifyPasswordResult result;
        try {
            result = authRestClient.post()
                    .uri("/api/v1/auth/verify-password")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("password", password))
                    .retrieve()
                    .body(VerifyPasswordResult.class);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Không thể xác thực mật khẩu tài khoản");
        }

        if (result == null || !result.valid()) {
            throw new IllegalArgumentException("Mật khẩu tài khoản không chính xác");
        }

        organizationRepository.delete(org);
    }

    private record VerifyPasswordResult(boolean valid) {
    }

    // ── ORG-09: View Members ─────────────────────────────────────────────

    @Transactional(readOnly = true)
    public MemberPageResponse listMembers(UUID orgId, UUID userId, int page, int size) {
        orgAccessService.requireMember(orgId, userId);
        Page<OrganizationMember> members = memberRepository.findByOrganizationIdAndStatus(
                orgId,
                MemberStatus.ACTIVE,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "joinedAt", "userId")));
        return MemberPageResponse.from(members);
    }

    // ── ORG-07: Remove Member ────────────────────────────────────────────

    @Transactional
    public void removeMember(UUID orgId, UUID targetUserId, UUID actorUserId) {
        orgAccessService.requireOwner(orgId, actorUserId);

        OrganizationMember target = memberRepository
                .findByOrganizationIdAndUserIdAndStatus(orgId, targetUserId, MemberStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found in this organization"));

        ensureAnotherOwnerRemains(orgId, target);
        target.setStatus(MemberStatus.REMOVED);
        memberRepository.save(target);
    }

    // ── ORG-08: Manage Role ──────────────────────────────────────────────

    @Transactional
    public MemberResponse updateMemberRole(UUID orgId, UUID targetUserId,
                                           UpdateMemberRoleRequest request, UUID actorUserId) {
        orgAccessService.requireOwner(orgId, actorUserId);

        OrgRole newRole;
        try {
            newRole = OrgRole.valueOf(request.role().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new UnprocessableEntityException("Invalid role: " + request.role()
                    + ". Allowed values: ORGANIZATION_OWNER, MEMBER");
        }

        OrganizationMember target = memberRepository
                .findByOrganizationIdAndUserIdAndStatus(orgId, targetUserId, MemberStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found in this organization"));

        if (target.getRole() == OrgRole.ORGANIZATION_OWNER && newRole != OrgRole.ORGANIZATION_OWNER) {
            ensureAnotherOwnerRemains(orgId, target);
        }
        target.setRole(newRole);
        return MemberResponse.from(memberRepository.save(target));
    }

    private void ensureAnotherOwnerRemains(UUID orgId, OrganizationMember target) {
        if (target.getRole() == OrgRole.ORGANIZATION_OWNER
                && memberRepository.countByOrganizationIdAndRoleAndStatus(
                        orgId, OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE) <= 1) {
            throw new LastOwnerException("Organization must retain at least one active owner");
        }
    }

    // ── Internal: check membership (for Project Service) ─────────────────

    @Transactional(readOnly = true)
    public InternalMemberResponse getInternalMember(UUID orgId, UUID userId) {
        OrganizationMember member = memberRepository
                .findByOrganizationIdAndUserIdAndStatus(orgId, userId, MemberStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Active member not found in this organization"));
        return InternalMemberResponse.from(member);
    }

    @Transactional(readOnly = true)
    public java.util.List<InternalMemberResponse> getInternalMembers(UUID orgId) {
        return memberRepository.findByOrganizationIdAndStatus(orgId, MemberStatus.ACTIVE).stream()
                .map(InternalMemberResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean shareActiveOrganization(UUID firstUserId, UUID secondUserId) {
        return memberRepository.existsSharedActiveOrganization(
                firstUserId,
                secondUserId,
                MemberStatus.ACTIVE,
                OrganizationStatus.ACTIVE);
    }

    // ── Helper methods ───────────────────────────────────────────────────

    private String generateSlug(String name) {
        String unaccented = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace("đ", "d")
                .replace("Đ", "D");
        String base = unaccented.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
        if (base.isEmpty()) base = "org";
        // Ensure uniqueness
        String slug = base;
        int counter = 1;
        while (organizationRepository.existsBySlug(slug)) {
            slug = base + "-" + counter++;
        }
        return slug;
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    private static String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
