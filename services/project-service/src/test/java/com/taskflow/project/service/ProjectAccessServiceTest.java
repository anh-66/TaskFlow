package com.taskflow.project.service;

import com.taskflow.project.client.OrgMembership;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.exception.ServiceUnavailableException;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.mockito.Mockito.*;

import java.util.Optional;
import java.util.UUID;

/***
 * Test for ProjectAccessService.
 * Yêu cầu test (Task 3.6):
 * - tạo thành công
 * - người ngoài org 403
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
        // Given: user is active member
        OrgMembership membership = new OrgMembership();
        membership.setRole("MEMBER");
        membership.setStatus("ACTIVE");

        when(organizationGateway.getMember(validOrgId, validUserId))
                .thenReturn(Optional.of(membership));

        // When
        OrgMembership result = projectAccessService.requireOrgMember(validOrgId, validUserId);

        // Then
        Assertions.assertNotNull(result);
        Assertions.assertEquals("MEMBER", result.role());
        Assertions.assertEquals("ACTIVE", result.status());
        verify(organizationGateway).getMember(validOrgId, validUserId);
    }

    @Test
    @DisplayName("requireOrgMember - user is NOT member should throw ResourceNotFoundException (403)")
    void requireOrgMember_userNotMember_throwsResourceNotFoundException() {
        // Given: user is not member
        when(organizationGateway.getMember(validOrgId, validUserId))
                .thenReturn(Optional.empty());

        // Then
        Assertions.assertThrows(ResourceNotFoundException.class, () -> {
            projectAccessService.requireOrgMember(validOrgId, validUserId);
        });
    }

    @Test
    @DisplayName("requireOrgMember - user has non-ACTIVE status should throw ResourceNotFoundException (403)")
    void requireOrgMember_userInactiveStatus_throwsResourceNotFoundException() {
        // Given: user exists but status is not ACTIVE
        OrgMembership membership = new OrgMembership();
        membership.setRole("MEMBER");
        membership.setStatus("INACTIVE");

        when(organizationGateway.getMember(validOrgId, validUserId))
                .thenReturn(Optional.of(membership));

        // Then
        Assertions.assertThrows(ResourceNotFoundException.class, () -> {
            projectAccessService.requireOrgMember(validOrgId, validUserId);
        });
    }

    @Test
    @DisplayName("requireOrgMember - Organization Service 503 should propagate")
    void requireOrgMember_organizationServiceUnavailable_throwsServiceUnavailableException() {
        // Given: Organization Service throws exception
        when(organizationGateway.getMember(validOrgId, validUserId))
                .thenThrow(new RuntimeException("Service unavailable"));

        // Then
        Assertions.assertThrows(ServiceUnavailableException.class, () -> {
            projectAccessService.requireOrgMember(validOrgId, validUserId);
        });
    }

    @Test
    @DisplayName("canCreateProject - ORGANIZATION_OWNER and MEMBER have permission")
    void canCreateProject_orgOwnerAndMember_havePermission() {
        // When
        boolean ownerResult = projectAccessService.canCreateProject("ORGANIZATION_OWNER");
        boolean memberResult = projectAccessService.canCreateProject("MEMBER");

        // Then
        Assertions.assertTrue(ownerResult);
        Assertions.assertTrue(memberResult);
    }

    @Test
    @DisplayName("canCreateProject - invalid role should not have permission")
    void canCreateProject_invalidRole_noPermission() {
        // When
        boolean invalidResult = projectAccessService.canCreateProject("INVALID_ROLE");
        boolean nullResult = projectAccessService.canCreateProject(null);

        // Then
        Assertions.assertFalse(invalidResult);
        Assertions.assertFalse(nullResult);
    }
}
