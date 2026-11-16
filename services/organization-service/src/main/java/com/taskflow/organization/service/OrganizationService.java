package com.taskflow.organization.service;

import com.taskflow.organization.dto.*;
import com.taskflow.organization.entity.*;
import com.taskflow.organization.exception.AccessDeniedException;
import com.taskflow.organization.exception.ResourceConflictException;
import com.taskflow.organization.exception.ResourceNotFoundException;
import com.taskflow.organization.exception.UnprocessableEntityException;
import com.taskflow.organization.repository.OrganizationMemberRepository;
import com.taskflow.organization.repository.OrganizationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class OrganizationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final Clock clock;

    public OrganizationService(
            OrganizationRepository organizationRepository,
            OrganizationMemberRepository memberRepository,
            Clock clock) {
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
        this.clock = clock;
    }

    // ── ORG-01: Create Organization ──────────────────────────────────────

    @Transactional
    public OrganizationResponse create(CreateOrganizationRequest request, UUID userId) {
        String slug = generateSlug(request.name());
        LocalDateTime now = nowUtc();

        Organization org = new Organization();
        org.setId(UUID.randomUUID());
        org.setName(request.name().trim());
        org.setSlug(slug);
        org.setDescription(trimOrNull(request.description()));
        org.setStatus(OrganizationStatus.ACTIVE);
        org.setCreatedBy(userId);
        org.setCreatedAt(now);
        org.setUpdatedAt(now);
        organizationRepository.save(org);

        // Automatically add creator as OWNER
        OrganizationMember owner = new OrganizationMember();
        owner.setId(UUID.randomUUID());
        owner.setOrganization(org);
        owner.setUserId(userId);
        owner.setRole(OrgRole.ORGANIZATION_OWNER);
        owner.setStatus(MemberStatus.ACTIVE);
        owner.setJoinedAt(now);
        memberRepository.save(owner);

        return OrganizationResponse.from(org);
    }

    // ── ORG-02: View Organization ────────────────────────────────────────

    @Transactional(readOnly = true)
    public OrganizationResponse getById(UUID orgId, UUID userId) {
        Organization org = requireActiveOrg(orgId);
        requireActiveMember(orgId, userId);
        return OrganizationResponse.from(org);
    }

    // ── List Organizations for current user ──────────────────────────────

    @Transactional(readOnly = true)
    public List<OrganizationResponse> listForUser(UUID userId) {
        List<UUID> orgIds = memberRepository.findByUserIdAndStatus(userId, MemberStatus.ACTIVE)
                .stream()
                .map(m -> m.getOrganization().getId())
                .toList();
        if (orgIds.isEmpty()) return List.of();
        return organizationRepository.findByIdInAndStatus(orgIds, OrganizationStatus.ACTIVE)
                .stream()
                .map(OrganizationResponse::from)
                .toList();
    }

    // ── ORG-03: Update Organization ──────────────────────────────────────

    @Transactional
    public OrganizationResponse update(UUID orgId, UpdateOrganizationRequest request, UUID userId) {
        Organization org = requireActiveOrg(orgId);
        requireOwner(orgId, userId);

        if (request.name() != null && !request.name().isBlank()) {
            org.setName(request.name().trim());
        }
        if (request.description() != null) {
            org.setDescription(request.description().isBlank() ? null : request.description().trim());
        }
        org.setUpdatedAt(nowUtc());
        return OrganizationResponse.from(organizationRepository.save(org));
    }

    // ── ORG-09: View Members ─────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers(UUID orgId, UUID userId) {
        requireActiveOrg(orgId);
        requireActiveMember(orgId, userId);
        return memberRepository.findByOrganizationIdAndStatus(orgId, MemberStatus.ACTIVE)
                .stream()
                .map(MemberResponse::from)
                .toList();
    }

    // ── ORG-07: Remove Member ────────────────────────────────────────────

    @Transactional
    public void removeMember(UUID orgId, UUID targetUserId, UUID actorUserId) {
        requireActiveOrg(orgId);
        requireOwner(orgId, actorUserId);

        if (actorUserId.equals(targetUserId)) {
            throw new UnprocessableEntityException("Owner cannot remove themselves from the organization");
        }

        OrganizationMember target = memberRepository
                .findByOrganizationIdAndUserIdAndStatus(orgId, targetUserId, MemberStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found in this organization"));

        target.setStatus(MemberStatus.REMOVED);
        memberRepository.save(target);
    }

    // ── ORG-08: Manage Role ──────────────────────────────────────────────

    @Transactional
    public MemberResponse updateMemberRole(UUID orgId, UUID targetUserId,
                                           UpdateMemberRoleRequest request, UUID actorUserId) {
        requireActiveOrg(orgId);
        requireOwner(orgId, actorUserId);

        OrgRole newRole;
        try {
            newRole = OrgRole.valueOf(request.role().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new UnprocessableEntityException("Invalid role: " + request.role()
                    + ". Allowed values: ORGANIZATION_OWNER, MEMBER");
        }

        if (actorUserId.equals(targetUserId)) {
            throw new UnprocessableEntityException("Owner cannot change their own role");
        }

        OrganizationMember target = memberRepository
                .findByOrganizationIdAndUserIdAndStatus(orgId, targetUserId, MemberStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found in this organization"));

        target.setRole(newRole);
        return MemberResponse.from(memberRepository.save(target));
    }

    // ── Internal: check membership (for Project Service) ─────────────────

    @Transactional(readOnly = true)
    public MemberResponse getInternalMember(UUID orgId, UUID userId) {
        OrganizationMember member = memberRepository
                .findByOrganizationIdAndUserIdAndStatus(orgId, userId, MemberStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "User is not an active member of this organization"));
        return MemberResponse.from(member);
    }

    // ── Helper methods ───────────────────────────────────────────────────

    Organization requireActiveOrg(UUID orgId) {
        return organizationRepository.findByIdAndStatus(orgId, OrganizationStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found"));
    }

    void requireActiveMember(UUID orgId, UUID userId) {
        if (!memberRepository.existsByOrganizationIdAndUserIdAndStatus(orgId, userId, MemberStatus.ACTIVE)) {
            throw new AccessDeniedException("You are not a member of this organization");
        }
    }

    void requireOwner(UUID orgId, UUID userId) {
        OrganizationMember member = memberRepository
                .findByOrganizationIdAndUserIdAndStatus(orgId, userId, MemberStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("You are not a member of this organization"));
        if (member.getRole() != OrgRole.ORGANIZATION_OWNER) {
            throw new AccessDeniedException("Only organization owners can perform this action");
        }
    }

    private String generateSlug(String name) {
        String base = name.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("[\\s]+", "-")
                .replaceAll("-+", "-")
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
