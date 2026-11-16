package com.taskflow.organization.service;

import com.taskflow.organization.entity.MemberStatus;
import com.taskflow.organization.entity.OrgRole;
import com.taskflow.organization.entity.Organization;
import com.taskflow.organization.entity.OrganizationMember;
import com.taskflow.organization.entity.OrganizationStatus;
import com.taskflow.organization.exception.InsufficientOrgRoleException;
import com.taskflow.organization.exception.NotOrgMemberException;
import com.taskflow.organization.exception.OrganizationNotFoundException;
import com.taskflow.organization.repository.OrganizationMemberRepository;
import com.taskflow.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.BDDMockito.given;

@ExtendWith(MockitoExtension.class)
class OrgAccessServiceTest {
    private final UUID orgId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Mock
    private OrganizationRepository organizationRepository;

    @Mock
    private OrganizationMemberRepository memberRepository;

    @InjectMocks
    private OrgAccessService orgAccessService;

    @Test
    void activeMemberOfMissingOrInactiveOrganizationGetsNotFound() {
        given(memberRepository.findByOrganization_IdAndUserId(orgId, userId))
                .willReturn(Optional.of(member(OrgRole.MEMBER, MemberStatus.ACTIVE)));
        given(organizationRepository.findByIdAndStatus(orgId, OrganizationStatus.ACTIVE))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> orgAccessService.requireMember(orgId, userId))
                .isInstanceOf(OrganizationNotFoundException.class);

        verify(memberRepository).findByOrganization_IdAndUserId(orgId, userId);
        verify(organizationRepository).findByIdAndStatus(orgId, OrganizationStatus.ACTIVE);
    }

    @Test
    void nonMemberGetsForbiddenWithoutLookingUpOrganization() {
        given(memberRepository.findByOrganization_IdAndUserId(orgId, userId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> orgAccessService.requireMember(orgId, userId))
                .isInstanceOf(NotOrgMemberException.class);

        verifyNoInteractions(organizationRepository);
    }

    @Test
    void regularMemberCannotRequireOwner() {
        OrganizationMember member = member(OrgRole.MEMBER, MemberStatus.ACTIVE);
        given(memberRepository.findByOrganization_IdAndUserId(orgId, userId)).willReturn(Optional.of(member));
        given(organizationRepository.findByIdAndStatus(orgId, OrganizationStatus.ACTIVE))
                .willReturn(Optional.of(activeOrganization()));

        assertThatThrownBy(() -> orgAccessService.requireOwner(orgId, userId))
                .isInstanceOf(InsufficientOrgRoleException.class);
    }

    @Test
    void activeOwnerCanRequireOwner() {
        OrganizationMember member = member(OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE);
        given(memberRepository.findByOrganization_IdAndUserId(orgId, userId)).willReturn(Optional.of(member));
        given(organizationRepository.findByIdAndStatus(orgId, OrganizationStatus.ACTIVE))
                .willReturn(Optional.of(activeOrganization()));

        assertThat(orgAccessService.requireOwner(orgId, userId)).isSameAs(member);
    }

    @Test
    void removedMemberGetsForbiddenWithoutLookingUpOrganization() {
        given(memberRepository.findByOrganization_IdAndUserId(orgId, userId))
                .willReturn(Optional.of(member(OrgRole.ORGANIZATION_OWNER, MemberStatus.REMOVED)));

        assertThatThrownBy(() -> orgAccessService.requireMember(orgId, userId))
                .isInstanceOf(NotOrgMemberException.class);

        verifyNoInteractions(organizationRepository);
    }

    private OrganizationMember member(OrgRole role, MemberStatus status) {
        OrganizationMember member = new OrganizationMember();
        member.setRole(role);
        member.setStatus(status);
        return member;
    }

    private Organization activeOrganization() {
        Organization organization = new Organization();
        organization.setId(orgId);
        organization.setStatus(OrganizationStatus.ACTIVE);
        return organization;
    }
}
