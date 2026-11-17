package com.taskflow.organization.service;

import com.taskflow.organization.dto.MemberResponse;
import com.taskflow.organization.entity.Invitation;
import com.taskflow.organization.entity.InvitationStatus;
import com.taskflow.organization.entity.MemberStatus;
import com.taskflow.organization.entity.Organization;
import com.taskflow.organization.entity.OrganizationMember;
import com.taskflow.organization.entity.OrganizationStatus;
import com.taskflow.organization.entity.OrgRole;
import com.taskflow.organization.exception.AccessDeniedException;
import com.taskflow.organization.exception.ResourceConflictException;
import com.taskflow.organization.exception.UnprocessableEntityException;
import com.taskflow.organization.repository.InvitationRepository;
import com.taskflow.organization.repository.OrganizationMemberRepository;
import com.taskflow.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
/**
 * Integration test for invitation acceptance (ORG-05).
 * Covers: accept success, expired, wrong recipient, accept twice, re-activate REMOVED member.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import({InvitationService.class, OrgAccessService.class,
        InvitationAcceptanceIntegrationTest.ServiceTestConfiguration.class})
class InvitationAcceptanceIntegrationTest {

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
    }

    @Autowired
    private InvitationService invitationService;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private InvitationRepository invitationRepository;

    @Autowired
    private OrganizationMemberRepository memberRepository;

    private static final UUID USER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final String EMAIL = "user@example.com";
    private static final String RAW_TOKEN = "valid-invitation-token";
    private static final String TOKEN_HASH = InvitationService.hashToken(RAW_TOKEN);

    @Test
    void accept_validInvitation_createsActiveMemberAndMarksAccepted() {
        Organization org = saveOrganization();
        saveInvitation(org, EMAIL, TOKEN_HASH, InvitationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).plusDays(1));

        MemberResponse response = invitationService.accept(RAW_TOKEN, USER_ID, EMAIL);

        assertThat(response.userId()).isEqualTo(USER_ID);
        assertThat(response.status()).isEqualTo(MemberStatus.ACTIVE.name());
        assertThat(response.role()).isEqualTo(OrgRole.MEMBER.name());

        Invitation invitation = invitationRepository.findByTokenHash(TOKEN_HASH).orElseThrow();
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);

        OrganizationMember member = memberRepository.findByOrganization_IdAndUserId(org.getId(), USER_ID)
                .orElseThrow();
        assertThat(member.getStatus()).isEqualTo(MemberStatus.ACTIVE);
    }

    @Test
    void accept_expiredInvitation_marksExpiredAndReturns422() {
        Organization org = saveOrganization();
        saveInvitation(org, EMAIL, TOKEN_HASH, InvitationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));

        assertThatThrownBy(() -> invitationService.accept(RAW_TOKEN, USER_ID, EMAIL))
                .isInstanceOf(UnprocessableEntityException.class)
                .hasMessageContaining("expired");

        Invitation invitation = invitationRepository.findByTokenHash(TOKEN_HASH).orElseThrow();
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.EXPIRED);
    }

    @Test
    void accept_wrongEmail_returns403() {
        Organization org = saveOrganization();
        saveInvitation(org, EMAIL, TOKEN_HASH, InvitationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).plusDays(1));

        assertThatThrownBy(() -> invitationService.accept(RAW_TOKEN, USER_ID, "other@example.com"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("email");

        Invitation invitation = invitationRepository.findByTokenHash(TOKEN_HASH).orElseThrow();
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(memberRepository.findByOrganization_IdAndUserId(org.getId(), USER_ID)).isEmpty();
    }

    @Test
    void acceptTwice_secondReturns422() {
        Organization org = saveOrganization();
        saveInvitation(org, EMAIL, TOKEN_HASH, InvitationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).plusDays(1));

        MemberResponse first = invitationService.accept(RAW_TOKEN, USER_ID, EMAIL);
        assertThat(first.status()).isEqualTo(MemberStatus.ACTIVE.name());

        assertThatThrownBy(() -> invitationService.accept(RAW_TOKEN, USER_ID, EMAIL))
                .isInstanceOf(UnprocessableEntityException.class)
                .hasMessageContaining("already been accepted");

        assertThat(memberRepository.countByOrganizationIdAndRoleAndStatus(
                org.getId(), OrgRole.MEMBER, MemberStatus.ACTIVE)).isEqualTo(1);
    }

    @Test
    void accept_removedMember_reactivatesInsteadOfDuplicate() {
        Organization org = saveOrganization();
        saveInvitation(org, EMAIL, TOKEN_HASH, InvitationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).plusDays(1));
        saveMember(org, USER_ID, OrgRole.MEMBER, MemberStatus.REMOVED);

        MemberResponse response = invitationService.accept(RAW_TOKEN, USER_ID, EMAIL);
        assertThat(response.status()).isEqualTo(MemberStatus.ACTIVE.name());

        long count = memberRepository.countByOrganizationIdAndRoleAndStatus(
                org.getId(), OrgRole.MEMBER, MemberStatus.ACTIVE);
        assertThat(count).isEqualTo(1);

        OrganizationMember member = memberRepository.findByOrganization_IdAndUserId(org.getId(), USER_ID)
                .orElseThrow();
        assertThat(member.getStatus()).isEqualTo(MemberStatus.ACTIVE);

        Invitation invitation = invitationRepository.findByTokenHash(TOKEN_HASH).orElseThrow();
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.ACCEPTED);
    }


    @Test
    void reject_success_marksRejectedAndNoMemberCreated() {
        Organization org = saveOrganization();
        saveInvitation(org, EMAIL, TOKEN_HASH, InvitationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).plusDays(1));

        invitationService.reject(RAW_TOKEN, USER_ID, EMAIL);

        Invitation invitation = invitationRepository.findByTokenHash(TOKEN_HASH).orElseThrow();
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.REJECTED);
        assertThat(memberRepository.findByOrganization_IdAndUserId(org.getId(), USER_ID)).isEmpty();
    }

    @Test
    void reject_wrongEmail_returns403AndStaysPending() {
        Organization org = saveOrganization();
        saveInvitation(org, EMAIL, TOKEN_HASH, InvitationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).plusDays(1));

        assertThatThrownBy(() -> invitationService.reject(RAW_TOKEN, USER_ID, "other@example.com"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("email");

        Invitation invitation = invitationRepository.findByTokenHash(TOKEN_HASH).orElseThrow();
        assertThat(invitation.getStatus()).isEqualTo(InvitationStatus.PENDING);
        assertThat(memberRepository.findByOrganization_IdAndUserId(org.getId(), USER_ID)).isEmpty();
    }

    @Test
    void scheduledMarkExpiredInvitations_marksOverduePendingAsExpired() {
        Organization org = saveOrganization();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        saveInvitation(org, "overdue@example.com", InvitationService.hashToken("overdue-token"),
                InvitationStatus.PENDING, now.minusMinutes(1));
        saveInvitation(org, "future@example.com", InvitationService.hashToken("future-token"),
                InvitationStatus.PENDING, now.plusDays(1));

        invitationService.markExpiredInvitations();

        assertThat(invitationRepository.findByTokenHash(InvitationService.hashToken("overdue-token"))
                .orElseThrow().getStatus()).isEqualTo(InvitationStatus.EXPIRED);
        assertThat(invitationRepository.findByTokenHash(InvitationService.hashToken("future-token"))
                .orElseThrow().getStatus()).isEqualTo(InvitationStatus.PENDING);
    }

    /*──────────────────── helpers ────────────────────*/

    private Organization saveOrganization() {
        Organization org = new Organization();
        org.setName("Test Org");
        org.setSlug("test-org-" + UUID.randomUUID());
        org.setCreatedBy(USER_ID);
        org.setStatus(OrganizationStatus.ACTIVE);
        return organizationRepository.saveAndFlush(org);
    }

    private Invitation saveInvitation(Organization org, String email, String tokenHash,
                                      InvitationStatus status, LocalDateTime expiresAt) {
        Invitation invitation = new Invitation();
        invitation.setOrganization(org);
        invitation.setEmail(email);
        invitation.setRole(OrgRole.MEMBER);
        invitation.setTokenHash(tokenHash);
        invitation.setStatus(status);
        invitation.setExpiresAt(expiresAt);
        invitation.setInvitedBy(USER_ID);
        return invitationRepository.saveAndFlush(invitation);
    }

    private OrganizationMember saveMember(Organization org, UUID userId, OrgRole role,
                                          MemberStatus status) {
        OrganizationMember member = new OrganizationMember();
        member.setOrganization(org);
        member.setUserId(userId);
        member.setRole(role);
        member.setStatus(status);
        member.setJoinedAt(LocalDateTime.now(ZoneOffset.UTC));
        return memberRepository.saveAndFlush(member);
    }

    @TestConfiguration
    static class ServiceTestConfiguration {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }
}