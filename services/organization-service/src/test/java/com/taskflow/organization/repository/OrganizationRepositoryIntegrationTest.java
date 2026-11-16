package com.taskflow.organization.repository;

import com.taskflow.organization.entity.Invitation;
import com.taskflow.organization.entity.InvitationStatus;
import com.taskflow.organization.entity.MemberStatus;
import com.taskflow.organization.entity.OrgRole;
import com.taskflow.organization.entity.Organization;
import com.taskflow.organization.entity.OrganizationMember;
import com.taskflow.organization.entity.OrganizationStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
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
    }

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private OrganizationMemberRepository memberRepository;

    @Autowired
    private InvitationRepository invitationRepository;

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
        OrganizationMember member = new OrganizationMember();
        member.setOrganization(organization);
        member.setUserId(userId);
        member.setRole(role);
        member.setStatus(status);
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
}
