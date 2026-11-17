package com.taskflow.organization.service;

import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.dto.InternalMemberResponse;
import com.taskflow.organization.dto.UpdateMemberRoleRequest;
import com.taskflow.organization.entity.MemberStatus;
import com.taskflow.organization.entity.OrgRole;
import com.taskflow.organization.entity.Organization;
import com.taskflow.organization.entity.OrganizationMember;
import com.taskflow.organization.exception.LastOwnerException;
import com.taskflow.organization.exception.ResourceNotFoundException;
import com.taskflow.organization.repository.OrganizationMemberRepository;
import com.taskflow.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class OrganizationServiceTest {

    private static final UUID ORG_ID = UUID.randomUUID();
    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final UUID OTHER_USER_ID = UUID.randomUUID();
    private static final LocalDateTime JOINED_AT = LocalDateTime.of(2026, 11, 13, 10, 0);

    @Mock
    private OrganizationRepository organizationRepository;
    @Mock
    private OrganizationMemberRepository memberRepository;
    @Mock
    private OrgAccessService orgAccessService;
    @Mock
    private Clock clock;

    @InjectMocks
    private OrganizationService organizationService;

    @Test
    void updateMemberRoleChangesActiveMemberRole() {
        OrganizationMember target = member(OTHER_USER_ID, OrgRole.MEMBER);
        given(memberRepository.findByOrganizationIdAndUserIdAndStatus(
                ORG_ID, OTHER_USER_ID, MemberStatus.ACTIVE)).willReturn(Optional.of(target));
        given(memberRepository.save(target)).willReturn(target);

        MemberResponse response = organizationService.updateMemberRole(
                ORG_ID, OTHER_USER_ID, new UpdateMemberRoleRequest("ORGANIZATION_OWNER"), OWNER_ID);

        assertThat(response.role()).isEqualTo("ORGANIZATION_OWNER");
        assertThat(target.getRole()).isEqualTo(OrgRole.ORGANIZATION_OWNER);
        verify(orgAccessService).requireOwner(ORG_ID, OWNER_ID);
        verify(memberRepository).save(target);
    }

    @Test
    void removeMemberSoftDeletesActiveMember() {
        OrganizationMember target = member(OTHER_USER_ID, OrgRole.MEMBER);
        given(memberRepository.findByOrganizationIdAndUserIdAndStatus(
                ORG_ID, OTHER_USER_ID, MemberStatus.ACTIVE)).willReturn(Optional.of(target));
        given(memberRepository.save(target)).willReturn(target);

        organizationService.removeMember(ORG_ID, OTHER_USER_ID, OWNER_ID);

        assertThat(target.getStatus()).isEqualTo(MemberStatus.REMOVED);
        verify(memberRepository).save(target);
    }

    @Test
    void removeLastOwnerThrowsLastOwnerException() {
        OrganizationMember owner = member(OWNER_ID, OrgRole.ORGANIZATION_OWNER);
        given(memberRepository.findByOrganizationIdAndUserIdAndStatus(
                ORG_ID, OWNER_ID, MemberStatus.ACTIVE)).willReturn(Optional.of(owner));
        given(memberRepository.countByOrganizationIdAndRoleAndStatus(
                ORG_ID, OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE)).willReturn(1L);

        assertThatThrownBy(() -> organizationService.removeMember(ORG_ID, OWNER_ID, OWNER_ID))
                .isInstanceOf(LastOwnerException.class);

        verify(memberRepository, never()).save(owner);
    }

    @Test
    void demoteLastOwnerThrowsLastOwnerException() {
        OrganizationMember owner = member(OWNER_ID, OrgRole.ORGANIZATION_OWNER);
        given(memberRepository.findByOrganizationIdAndUserIdAndStatus(
                ORG_ID, OWNER_ID, MemberStatus.ACTIVE)).willReturn(Optional.of(owner));
        given(memberRepository.countByOrganizationIdAndRoleAndStatus(
                ORG_ID, OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE)).willReturn(1L);

        assertThatThrownBy(() -> organizationService.updateMemberRole(
                ORG_ID, OWNER_ID, new UpdateMemberRoleRequest("MEMBER"), OWNER_ID))
                .isInstanceOf(LastOwnerException.class);

        verify(memberRepository, never()).save(owner);
    }

    @Test
    void ownerCanLeaveWhenAnotherOwnerRemains() {
        OrganizationMember owner = member(OWNER_ID, OrgRole.ORGANIZATION_OWNER);
        given(memberRepository.findByOrganizationIdAndUserIdAndStatus(
                ORG_ID, OWNER_ID, MemberStatus.ACTIVE)).willReturn(Optional.of(owner));
        given(memberRepository.countByOrganizationIdAndRoleAndStatus(
                ORG_ID, OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE)).willReturn(2L);
        given(memberRepository.save(owner)).willReturn(owner);

        organizationService.removeMember(ORG_ID, OWNER_ID, OWNER_ID);

        assertThat(owner.getStatus()).isEqualTo(MemberStatus.REMOVED);
        verify(memberRepository).save(owner);
    }

    @Test
    void missingActiveMemberReturnsNotFound() {
        given(memberRepository.findByOrganizationIdAndUserIdAndStatus(
                ORG_ID, OTHER_USER_ID, MemberStatus.ACTIVE)).willReturn(Optional.empty());

        assertThatThrownBy(() -> organizationService.removeMember(ORG_ID, OTHER_USER_ID, OWNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(organizationRepository);
    }

    @Test
    void getInternalMemberReturnsActiveMembership() {
        OrganizationMember owner = member(OWNER_ID, OrgRole.ORGANIZATION_OWNER);
        given(memberRepository.findByOrganizationIdAndUserIdAndStatus(
                ORG_ID, OWNER_ID, MemberStatus.ACTIVE)).willReturn(Optional.of(owner));

        InternalMemberResponse response = organizationService.getInternalMember(ORG_ID, OWNER_ID);

        assertThat(response.organizationId()).isEqualTo(ORG_ID);
        assertThat(response.userId()).isEqualTo(OWNER_ID);
        assertThat(response.role()).isEqualTo("ORGANIZATION_OWNER");
        assertThat(response.status()).isEqualTo("ACTIVE");
    }

    @Test
    void getInternalMemberReturnsNotFoundWhenMembershipIsNotActive() {
        given(memberRepository.findByOrganizationIdAndUserIdAndStatus(
                ORG_ID, OWNER_ID, MemberStatus.ACTIVE)).willReturn(Optional.empty());

        assertThatThrownBy(() -> organizationService.getInternalMember(ORG_ID, OWNER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private OrganizationMember member(UUID userId, OrgRole role) {
        Organization organization = new Organization();
        organization.setId(ORG_ID);

        OrganizationMember member = new OrganizationMember();
        member.setId(UUID.randomUUID());
        member.setOrganization(organization);
        member.setUserId(userId);
        member.setRole(role);
        member.setStatus(MemberStatus.ACTIVE);
        member.setJoinedAt(JOINED_AT);
        return member;
    }
}
