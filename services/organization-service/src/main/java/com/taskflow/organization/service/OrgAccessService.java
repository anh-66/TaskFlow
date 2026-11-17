package com.taskflow.organization.service;

import com.taskflow.organization.entity.MemberStatus;
import com.taskflow.organization.entity.OrgRole;
import com.taskflow.organization.entity.OrganizationMember;
import com.taskflow.organization.entity.OrganizationStatus;
import com.taskflow.organization.exception.InsufficientOrgRoleException;
import com.taskflow.organization.exception.NotOrgMemberException;
import com.taskflow.organization.exception.OrganizationNotFoundException;
import com.taskflow.organization.repository.OrganizationMemberRepository;
import com.taskflow.organization.repository.OrganizationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class OrgAccessService {
    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;

    public OrgAccessService(
            OrganizationRepository organizationRepository,
            OrganizationMemberRepository memberRepository) {
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
    }

    public OrganizationMember requireMember(UUID orgId, UUID userId) {
        // Check membership first so callers without membership cannot probe organization IDs.
        OrganizationMember member = memberRepository.findByOrganization_IdAndUserId(orgId, userId)
                .filter(candidate -> candidate.getStatus() == MemberStatus.ACTIVE)
                .orElseThrow(() -> new NotOrgMemberException(
                        "You are not an active member of this organization"));

        organizationRepository.findByIdAndStatus(orgId, OrganizationStatus.ACTIVE)
                .orElseThrow(() -> new OrganizationNotFoundException("Organization not found"));
        return member;
    }

    public OrganizationMember requireOwner(UUID orgId, UUID userId) {
        OrganizationMember member = requireMember(orgId, userId);
        if (member.getRole() != OrgRole.ORGANIZATION_OWNER) {
            throw new InsufficientOrgRoleException("Only organization owners can perform this action");
        }
        return member;
    }
}
