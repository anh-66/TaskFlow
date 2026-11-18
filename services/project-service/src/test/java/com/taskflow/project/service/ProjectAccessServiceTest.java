package com.taskflow.project.service;

import com.taskflow.project.dto.OrgMembership;
import com.taskflow.project.gateway.OrganizationGateway;
import com.taskflow.common.exception.ServiceUnavailableException;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Test for ProjectAccessService.
 * Yêu cầu test (Task 3.6):
 * - tạo thành công
 * - người ngoài org 403 (AccessDeniedException)
 * - Organization Service chết 503
 * - ngày không hợp lệ 422 (test ở controller layer)
 */
@ExtendWith(MockitoExtension.class)
class ProjectAccessServiceTest {

    @Mock
    private OrganizationGateway organizationGateway;

    @InjectMocks
    private ProjectAccessService projectAccessService;

    private UUID validOrgId;
    private UUID validUserId;
    private UUID invalidUserId;

    @BeforeEach
    void setUp() {
        validOrgId = UUID.randomUUID();
        validUserId = UUID.randomUUID();
        invalidUserId = UUID.randomUUID();
    }

    @Test
    @DisplayName("requireOrgMember - user is ACTIVE member should return membership")
    void requireOrgMember_userIsActiveMember_returnsMembership() {
        OrgMembership membership = new OrgMembership("MEMBER", "ACTIVE");

        when(organizationGateway.getMember(validOrgId, validUserId))
                .thenReturn(Optional.of(membership));

        OrgMembership result = projectAccessService.requireOrgMember(validOrgId, validUserId);

        assertThat(result).isNotNull();
        assertThat(result.role()).isEqualTo("MEMBER");
        assertThat(result.status()).isEqualTo("ACTIVE");
        verify(organizationGateway).getMember(validOrgId, validUserId);
    }

    @Test
    @DisplayName("requireOrgMember - user is NOT member should throw AccessDeniedException (403)")
    void requireOrgMember_userNotMember_throwsAccessDeniedException() {
        when(organizationGateway.getMember(validOrgId, validUserId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectAccessService.requireOrgMember(validOrgId, validUserId))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("requireOrgMember - user has non-ACTIVE status should throw AccessDeniedException (403)")
    void requireOrgMember_userInactiveStatus_throwsAccessDeniedException() {
        OrgMembership membership = new OrgMembership("MEMBER", "INACTIVE");

        when(organizationGateway.getMember(validOrgId, validUserId))
                .thenReturn(Optional.of(membership));

        assertThatThrownBy(() -> projectAccessService.requireOrgMember(validOrgId, validUserId))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("requireOrgMember - Organization Service 503 should propagate")
    void requireOrgMember_organizationServiceUnavailable_throwsServiceUnavailableException() {
        when(organizationGateway.getMember(validOrgId, validUserId))
                .thenThrow(new RuntimeException("Service unavailable"));

        assertThatThrownBy(() -> projectAccessService.requireOrgMember(validOrgId, validUserId))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    @DisplayName("canCreateProject - ORGANIZATION_OWNER and MEMBER have permission")
    void canCreateProject_orgOwnerAndMember_havePermission() {
        assertThat(projectAccessService.canCreateProject("ORGANIZATION_OWNER")).isTrue();
        assertThat(projectAccessService.canCreateProject("MEMBER")).isTrue();
        assertThat(projectAccessService.canCreateProject("GUEST")).isFalse();
        assertThat(projectAccessService.canCreateProject(null)).isFalse();
    }
}
