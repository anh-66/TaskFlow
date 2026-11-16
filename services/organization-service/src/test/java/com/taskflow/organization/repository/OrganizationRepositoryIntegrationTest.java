package com.taskflow.organization.repository;

import com.taskflow.organization.entity.Invitation;
import com.taskflow.organization.entity.InvitationStatus;
import com.taskflow.organization.entity.MemberStatus;
import com.taskflow.organization.entity.OrgRole;
import com.taskflow.organization.entity.Organization;
import com.taskflow.organization.entity.OrganizationMember;
import com.taskflow.organization.entity.OrganizationStatus;
import com.taskflow.organization.dto.CreateOrganizationRequest;
import com.taskflow.organization.dto.CreateOrganizationResponse;
import com.taskflow.organization.dto.InvitationResponse;
import com.taskflow.organization.dto.InviteMemberRequest;
import com.taskflow.organization.dto.MemberPageResponse;
import com.taskflow.organization.dto.OrganizationPageResponse;
import com.taskflow.organization.dto.OrganizationResponse;
import com.taskflow.organization.dto.UpdateOrganizationRequest;
import com.taskflow.organization.exception.InsufficientOrgRoleException;
import com.taskflow.organization.exception.NotOrgMemberException;
import com.taskflow.organization.exception.ResourceConflictException;
import com.taskflow.organization.service.InvitationService;
import com.taskflow.organization.service.OrgAccessService;
import com.taskflow.organization.service.OrganizationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import({OrganizationService.class, OrgAccessService.class, InvitationService.class,
        OrganizationRepositoryIntegrationTest.ServiceTestConfiguration.class})
class OrganizationRepositoryIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("organization_db")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.flyway.enabled", () -> true);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("invitation.token-ttl", () -> "7d");
    }

    @Autowired
    private OrganizationRepository organizationRepository;

    @MockitoSpyBean
    private OrganizationMemberRepository memberRepository;

    @Autowired
    private OrganizationService organizationService;

    @Autowired
    private InvitationRepository invitationRepository;

    @Autowired
    private InvitationService invitationService;

    @Test
    void createsOrganizationAndAddsCreatorAsActiveOwner() {
        UUID creatorId = UUID.randomUUID();

        CreateOrganizationResponse response = organizationService.create(
                new CreateOrganizationRequest("Công ty Đẹp", "A description"), creatorId);

        Organization created = organizationRepository.findById(response.id()).orElseThrow();
        OrganizationMember owner = memberRepository.findByOrganization_IdAndUserId(response.id(), creatorId)
                .orElseThrow();
        assertThat(created.getCreatedBy()).isEqualTo(creatorId);
        assertThat(owner.getRole()).isEqualTo(OrgRole.ORGANIZATION_OWNER);
        assertThat(owner.getStatus()).isEqualTo(MemberStatus.ACTIVE);
        assertThat(response.name()).isEqualTo("Công ty Đẹp");
        assertThat(response.slug()).isEqualTo("cong-ty-dep");
        assertThat(response.description()).isEqualTo("A description");
        assertThat(response.status()).isEqualTo("ACTIVE");
        assertThat(response.myRole()).isEqualTo("ORGANIZATION_OWNER");
    }

    @Test
    void appendsNumericSuffixWhenSlugAlreadyExists() {
        UUID firstCreatorId = UUID.randomUUID();
        UUID secondCreatorId = UUID.randomUUID();
        CreateOrganizationRequest request = new CreateOrganizationRequest("Công ty Đẹp", null);

        CreateOrganizationResponse first = organizationService.create(request, firstCreatorId);
        CreateOrganizationResponse second = organizationService.create(request, secondCreatorId);

        assertThat(first.slug()).isEqualTo("cong-ty-dep");
        assertThat(second.slug()).isEqualTo("cong-ty-dep-1");
    }

    @Test
    void listsOnlyCurrentUsersActiveOrganizationsWithTheirRolesAndPageMetadata() {
        UUID currentUserId = UUID.randomUUID();
        Organization ownedOrganization = saveOrganization(OrganizationStatus.ACTIVE);
        Organization memberOrganization = saveOrganization(OrganizationStatus.ACTIVE);
        Organization otherUsersOrganization = saveOrganization(OrganizationStatus.ACTIVE);
        Organization removedMembershipOrganization = saveOrganization(OrganizationStatus.ACTIVE);
        Organization inactiveOrganization = saveOrganization(OrganizationStatus.INACTIVE);

        saveMember(ownedOrganization, currentUserId, OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE);
        saveMember(memberOrganization, currentUserId, OrgRole.MEMBER, MemberStatus.ACTIVE);
        saveMember(otherUsersOrganization, UUID.randomUUID(), OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE);
        saveMember(removedMembershipOrganization, currentUserId, OrgRole.MEMBER, MemberStatus.REMOVED);
        saveMember(inactiveOrganization, currentUserId, OrgRole.MEMBER, MemberStatus.ACTIVE);

        OrganizationPageResponse firstPage = organizationService.listForUser(currentUserId, 0, 1);
        OrganizationPageResponse secondPage = organizationService.listForUser(currentUserId, 1, 1);

        assertThat(firstPage.page()).isZero();
        assertThat(firstPage.size()).isEqualTo(1);
        assertThat(firstPage.totalElements()).isEqualTo(2);
        assertThat(secondPage.page()).isEqualTo(1);
        assertThat(secondPage.totalPages()).isEqualTo(2);

        Map<UUID, String> listedRoles = Stream
                .concat(firstPage.content().stream(), secondPage.content().stream())
                .collect(Collectors.toMap(
                        OrganizationPageResponse.OrganizationSummary::id,
                        OrganizationPageResponse.OrganizationSummary::myRole));
        assertThat(listedRoles).containsOnlyKeys(ownedOrganization.getId(), memberOrganization.getId());
        assertThat(listedRoles).containsEntry(ownedOrganization.getId(), "ORGANIZATION_OWNER");
        assertThat(listedRoles).containsEntry(memberOrganization.getId(), "MEMBER");
    }

    @Test
    void ownerCanPartiallyUpdateOrganizationWithoutChangingSlug() {
        UUID ownerId = UUID.randomUUID();
        CreateOrganizationResponse created = organizationService.create(
                new CreateOrganizationRequest("Original Org", "Original description"), ownerId);

        OrganizationResponse updated = organizationService.update(
                created.id(), new UpdateOrganizationRequest(null, "Updated description"), ownerId);

        assertThat(updated.name()).isEqualTo("Original Org");
        assertThat(updated.description()).isEqualTo("Updated description");
        assertThat(updated.slug()).isEqualTo(created.slug());
    }

    @Test
    void regularMemberCannotUpdateOrganization() {
        UUID ownerId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        CreateOrganizationResponse created = organizationService.create(
                new CreateOrganizationRequest("Protected Org", null), ownerId);
        Organization organization = organizationRepository.findById(created.id()).orElseThrow();
        saveMember(organization, memberId, OrgRole.MEMBER, MemberStatus.ACTIVE);

        assertThatThrownBy(() -> organizationService.update(
                created.id(), new UpdateOrganizationRequest("Unauthorized", null), memberId))
                .isInstanceOf(InsufficientOrgRoleException.class);

        assertThat(organizationRepository.findById(created.id()).orElseThrow().getName())
                .isEqualTo("Protected Org");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void rollsBackOrganizationWhenOwnerMembershipCreationFails() {
        long organizationCountBefore = organizationRepository.count();
        long membershipCountBefore = memberRepository.count();
        doThrow(new IllegalStateException("simulated membership persistence failure"))
                .when(memberRepository).save(any(OrganizationMember.class));

        assertThatThrownBy(() -> organizationService.create(
                new CreateOrganizationRequest("Rollback Org", null), UUID.randomUUID()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("simulated membership persistence failure");

        assertThat(organizationRepository.count()).isEqualTo(organizationCountBefore);
        assertThat(memberRepository.count()).isEqualTo(membershipCountBefore);
    }

    @Test
    void listsActiveMembersWithPaginationAndAllowsAnyActiveMemberToView() {
        UUID ownerId = UUID.randomUUID();
        UUID firstMemberId = UUID.randomUUID();
        UUID secondMemberId = UUID.randomUUID();
        UUID removedMemberId = UUID.randomUUID();
        Organization organization = saveOrganization(OrganizationStatus.ACTIVE);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        saveMember(organization, ownerId, OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE, now);
        saveMember(organization, firstMemberId, OrgRole.MEMBER, MemberStatus.ACTIVE, now.plusMinutes(1));
        saveMember(organization, secondMemberId, OrgRole.MEMBER, MemberStatus.ACTIVE, now.plusMinutes(2));
        saveMember(organization, removedMemberId, OrgRole.MEMBER, MemberStatus.REMOVED, now.plusMinutes(3));

        MemberPageResponse firstPage = organizationService.listMembers(organization.getId(), firstMemberId, 0, 2);
        MemberPageResponse secondPage = organizationService.listMembers(organization.getId(), firstMemberId, 1, 2);

        assertThat(firstPage.page()).isZero();
        assertThat(firstPage.size()).isEqualTo(2);
        assertThat(firstPage.totalElements()).isEqualTo(3);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(firstPage.content()).extracting(MemberPageResponse.MemberSummary::userId)
                .containsExactly(ownerId, firstMemberId);
        assertThat(secondPage.content()).extracting(MemberPageResponse.MemberSummary::userId)
                .containsExactly(secondMemberId);
        assertThat(Stream.concat(firstPage.content().stream(), secondPage.content().stream())
                .map(MemberPageResponse.MemberSummary::userId))
                .doesNotContain(removedMemberId);
    }

    @Test
    void outsiderCannotListOrganizationMembers() {
        UUID ownerId = UUID.randomUUID();
        CreateOrganizationResponse created = organizationService.create(
                new CreateOrganizationRequest("Private Org", null), ownerId);

        assertThatThrownBy(() -> organizationService.listMembers(
                created.id(), UUID.randomUUID(), 0, 20))
                .isInstanceOf(NotOrgMemberException.class);
    }

    @Test
    void findsMembershipByOrganizationAndUser() {
        Organization organization = saveOrganization(OrganizationStatus.ACTIVE);
        UUID userId = UUID.randomUUID();
        OrganizationMember member = saveMember(organization, userId, OrgRole.MEMBER, MemberStatus.ACTIVE);

        assertThat(memberRepository.findByOrganization_IdAndUserId(organization.getId(), userId))
                .contains(member);
    }

    @Test
    void returnsPagedActiveOrganizationsForUser() {
        UUID userId = UUID.randomUUID();
        Organization activeOne = saveOrganization(OrganizationStatus.ACTIVE);
        Organization activeTwo = saveOrganization(OrganizationStatus.ACTIVE);
        Organization inactive = saveOrganization(OrganizationStatus.INACTIVE);

        saveMember(activeOne, userId, OrgRole.MEMBER, MemberStatus.ACTIVE);
        saveMember(activeTwo, userId, OrgRole.MEMBER, MemberStatus.ACTIVE);
        saveMember(inactive, userId, OrgRole.MEMBER, MemberStatus.ACTIVE);
        saveMember(saveOrganization(OrganizationStatus.ACTIVE), userId, OrgRole.MEMBER, MemberStatus.REMOVED);

        Page<Organization> firstPage = memberRepository.findOrganizationsForUser(
                userId, MemberStatus.ACTIVE, OrganizationStatus.ACTIVE, PageRequest.of(0, 1));
        Page<Organization> secondPage = memberRepository.findOrganizationsForUser(
                userId, MemberStatus.ACTIVE, OrganizationStatus.ACTIVE, PageRequest.of(1, 1));

        Set<UUID> pageOrganizationIds = Stream.concat(firstPage.getContent().stream(), secondPage.getContent().stream())
                .map(Organization::getId)
                .collect(Collectors.toSet());
        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(secondPage.getTotalElements()).isEqualTo(2);
        assertThat(pageOrganizationIds).containsExactlyInAnyOrder(activeOne.getId(), activeTwo.getId());
    }

    @Test
    void countsOnlyActiveOrganizationOwners() {
        Organization organization = saveOrganization(OrganizationStatus.ACTIVE);
        saveMember(organization, UUID.randomUUID(), OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE);
        saveMember(organization, UUID.randomUUID(), OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE);
        saveMember(organization, UUID.randomUUID(), OrgRole.ORGANIZATION_OWNER, MemberStatus.REMOVED);
        saveMember(organization, UUID.randomUUID(), OrgRole.MEMBER, MemberStatus.ACTIVE);

        assertThat(memberRepository.countByOrganizationIdAndRoleAndStatus(
                organization.getId(), OrgRole.ORGANIZATION_OWNER, MemberStatus.ACTIVE))
                .isEqualTo(2);
    }

    @Test
    void ownerCanInviteMemberAndOnlyTokenHashIsPersisted() {
        UUID ownerId = UUID.randomUUID();
        CreateOrganizationResponse created = organizationService.create(
                new CreateOrganizationRequest("Invite Org", null), ownerId);

        InvitationResponse response = invitationService.invite(
                created.id(), new InviteMemberRequest("User@Example.COM", "MEMBER"), ownerId);

        Invitation stored = invitationRepository.findById(response.invitationId()).orElseThrow();
        assertThat(response.email()).isEqualTo("user@example.com");
        assertThat(response.role()).isEqualTo("MEMBER");
        assertThat(response.token()).isNotBlank();
        assertThat(response.expiresAt()).isEqualTo(stored.getExpiresAt());
        assertThat(stored.getEmail()).isEqualTo("user@example.com");
        assertThat(stored.getTokenHash()).isEqualTo(sha256Hex(response.token()));
        assertThat(stored.getTokenHash()).isNotEqualTo(response.token());
        assertThat(invitationRepository.findByTokenHash(response.token())).isEmpty();
        assertThat(Duration.between(stored.getCreatedAt(), stored.getExpiresAt())).isEqualTo(Duration.ofDays(7));
    }

    @Test
    void duplicateUnexpiredPendingInvitationReturnsConflict() {
        UUID ownerId = UUID.randomUUID();
        CreateOrganizationResponse created = organizationService.create(
                new CreateOrganizationRequest("Duplicate Invite Org", null), ownerId);
        invitationService.invite(
                created.id(), new InviteMemberRequest("same@example.com", "MEMBER"), ownerId);

        assertThatThrownBy(() -> invitationService.invite(
                created.id(), new InviteMemberRequest("Same@Example.com", "MEMBER"), ownerId))
                .isInstanceOf(ResourceConflictException.class);
        assertThat(invitationRepository.findByOrganizationIdAndEmailAndStatus(
                created.id(), "same@example.com", InvitationStatus.PENDING))
                .hasValueSatisfying(invitation -> assertThat(invitation.getStatus())
                        .isEqualTo(InvitationStatus.PENDING));
    }

    @Test
    void regularMemberCannotInvite() {
        UUID ownerId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        CreateOrganizationResponse created = organizationService.create(
                new CreateOrganizationRequest("Member Invite Org", null), ownerId);
        saveMember(organizationRepository.findById(created.id()).orElseThrow(),
                memberId, OrgRole.MEMBER, MemberStatus.ACTIVE);

        assertThatThrownBy(() -> invitationService.invite(
                created.id(), new InviteMemberRequest("new@example.com", "MEMBER"), memberId))
                .isInstanceOf(InsufficientOrgRoleException.class);
        assertThat(invitationRepository.findByOrganizationIdAndEmailAndStatus(
                created.id(), "new@example.com", InvitationStatus.PENDING))
                .isEmpty();
    }

    @Test
    void findsInvitationByTokenHashAndPendingOrganizationEmail() {
        Organization organization = saveOrganization(OrganizationStatus.ACTIVE);
        Invitation pending = saveInvitation(
                organization, "invite@example.com", "a".repeat(64), InvitationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).plusDays(1));
        saveInvitation(organization, "invite@example.com", "b".repeat(64), InvitationStatus.ACCEPTED,
                LocalDateTime.now(ZoneOffset.UTC).minusDays(1));

        assertThat(invitationRepository.findByTokenHash(pending.getTokenHash())).contains(pending);
        assertThat(invitationRepository.findByOrganizationIdAndEmailAndStatus(
                organization.getId(), "invite@example.com", InvitationStatus.PENDING))
                .contains(pending);
    }

    @Test
    void marksOnlyExpiredPendingInvitationsAsExpired() {
        Organization organization = saveOrganization(OrganizationStatus.ACTIVE);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Invitation overdue = saveInvitation(
                organization, "overdue@example.com", "c".repeat(64), InvitationStatus.PENDING, now.minusSeconds(1));
        Invitation notYetDue = saveInvitation(
                organization, "future@example.com", "d".repeat(64), InvitationStatus.PENDING, now.plusDays(1));
        Invitation alreadyAccepted = saveInvitation(
                organization, "accepted@example.com", "e".repeat(64), InvitationStatus.ACCEPTED, now.minusDays(1));

        assertThat(invitationRepository.markExpiredInvitations(now)).isEqualTo(1);
        assertThat(invitationRepository.findById(overdue.getId()).orElseThrow().getStatus())
                .isEqualTo(InvitationStatus.EXPIRED);
        assertThat(invitationRepository.findById(notYetDue.getId()).orElseThrow().getStatus())
                .isEqualTo(InvitationStatus.PENDING);
        assertThat(invitationRepository.findById(alreadyAccepted.getId()).orElseThrow().getStatus())
                .isEqualTo(InvitationStatus.ACCEPTED);
    }

    private Organization saveOrganization(OrganizationStatus status) {
        Organization organization = new Organization();
        organization.setName("Organization " + UUID.randomUUID());
        organization.setSlug("org-" + UUID.randomUUID());
        organization.setCreatedBy(UUID.randomUUID());
        organization.setStatus(status);
        return organizationRepository.saveAndFlush(organization);
    }

    private OrganizationMember saveMember(
            Organization organization, UUID userId, OrgRole role, MemberStatus status) {
        return saveMember(organization, userId, role, status, LocalDateTime.now(ZoneOffset.UTC));
    }

    private OrganizationMember saveMember(
            Organization organization, UUID userId, OrgRole role, MemberStatus status, LocalDateTime joinedAt) {
        OrganizationMember member = new OrganizationMember();
        member.setOrganization(organization);
        member.setUserId(userId);
        member.setRole(role);
        member.setStatus(status);
        member.setJoinedAt(joinedAt);
        return memberRepository.saveAndFlush(member);
    }

    private Invitation saveInvitation(
            Organization organization,
            String email,
            String tokenHash,
            InvitationStatus status,
            LocalDateTime expiresAt) {
        Invitation invitation = new Invitation();
        invitation.setOrganization(organization);
        invitation.setEmail(email);
        invitation.setRole(OrgRole.MEMBER);
        invitation.setTokenHash(tokenHash);
        invitation.setStatus(status);
        invitation.setExpiresAt(expiresAt);
        invitation.setInvitedBy(UUID.randomUUID());
        return invitationRepository.saveAndFlush(invitation);
    }

    private static String sha256Hex(String value) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @TestConfiguration
    static class ServiceTestConfiguration {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }
}
