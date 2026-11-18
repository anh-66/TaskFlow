package com.taskflow.project.service;

import com.taskflow.project.dto.InternalProjectAccessResponse;
import com.taskflow.project.dto.InternalProjectMemberResponse;
import com.taskflow.project.dto.OrgMembership;
import com.taskflow.project.entity.Project;
import com.taskflow.project.entity.ProjectMember;
import com.taskflow.project.entity.ProjectStatus;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.gateway.OrganizationGateway;
import com.taskflow.project.repository.ProjectRepository;
import com.taskflow.project.repository.ProjectMemberRepository;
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
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private OrganizationGateway organizationGateway;

    @InjectMocks
    private ProjectAccessService projectAccessService;

    private UUID validOrgId;
    private UUID validUserId;
    private UUID invalidUserId;

    private UUID projectId;
    private UUID orgId;
    private UUID ownerId;
    private UUID memberId;
    private UUID outsiderId;
    private Project project;

    @BeforeEach
    void setUp() {
        validOrgId = UUID.randomUUID();
        validUserId = UUID.randomUUID();
        invalidUserId = UUID.randomUUID();

        projectId = UUID.randomUUID();
        orgId = UUID.randomUUID();
        ownerId = UUID.randomUUID();
        memberId = UUID.randomUUID();
        outsiderId = UUID.randomUUID();
        project = new Project();
        project.setId(projectId);
        project.setOrganizationId(orgId);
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

    /* ==================== requireProjectAccess ==================== */

    @Test
    @DisplayName("internal access - org member and project member returns both roles")
    void getInternalProjectAccess_withBothMemberships_returnsBothRoles() {
        project.setStatus(ProjectStatus.ARCHIVED);
        ProjectMember member = projectMember(memberId, ProjectMember.ProjectMemberStatus.ACTIVE,
                ProjectMember.ProjectMemberRole.PROJECT_MANAGER);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, memberId))
                .thenReturn(Optional.of(new OrgMembership("MEMBER", "ACTIVE")));
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, memberId))
                .thenReturn(Optional.of(member));

        InternalProjectAccessResponse response =
                projectAccessService.getInternalProjectAccess(projectId, memberId);

        assertThat(response.projectId()).isEqualTo(projectId);
        assertThat(response.organizationId()).isEqualTo(orgId);
        assertThat(response.projectStatus()).isEqualTo("ARCHIVED");
        assertThat(response.orgRole()).isEqualTo("MEMBER");
        assertThat(response.projectRole()).isEqualTo("PROJECT_MANAGER");
    }

    @Test
    @DisplayName("internal access - org member without project membership has null project role")
    void getInternalProjectAccess_orgOnly_returnsNullProjectRole() {
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, memberId))
                .thenReturn(Optional.of(new OrgMembership("ORGANIZATION_OWNER", "ACTIVE")));
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, memberId))
                .thenReturn(Optional.empty());

        InternalProjectAccessResponse response =
                projectAccessService.getInternalProjectAccess(projectId, memberId);

        assertThat(response.orgRole()).isEqualTo("ORGANIZATION_OWNER");
        assertThat(response.projectRole()).isNull();
    }

    @Test
    @DisplayName("internal access - project membership is returned even when org membership is absent")
    void getInternalProjectAccess_projectOnly_returnsNullOrgRole() {
        ProjectMember member = projectMember(memberId, ProjectMember.ProjectMemberStatus.ACTIVE,
                ProjectMember.ProjectMemberRole.MEMBER);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, memberId)).thenReturn(Optional.empty());
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, memberId))
                .thenReturn(Optional.of(member));

        InternalProjectAccessResponse response =
                projectAccessService.getInternalProjectAccess(projectId, memberId);

        assertThat(response.orgRole()).isNull();
        assertThat(response.projectRole()).isEqualTo("MEMBER");
    }

    @Test
    @DisplayName("internal access - no memberships returns null roles")
    void getInternalProjectAccess_noMemberships_returnsNullRoles() {
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, outsiderId)).thenReturn(Optional.empty());
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, outsiderId))
                .thenReturn(Optional.empty());

        InternalProjectAccessResponse response =
                projectAccessService.getInternalProjectAccess(projectId, outsiderId);

        assertThat(response.orgRole()).isNull();
        assertThat(response.projectRole()).isNull();
    }

    @Test
    @DisplayName("internal access - removed project membership has null project role")
    void getInternalProjectAccess_removedProjectMembership_returnsNullProjectRole() {
        ProjectMember member = projectMember(memberId, ProjectMember.ProjectMemberStatus.REMOVED,
                ProjectMember.ProjectMemberRole.MEMBER);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, memberId))
                .thenReturn(Optional.of(new OrgMembership("MEMBER", "ACTIVE")));
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, memberId))
                .thenReturn(Optional.of(member));

        InternalProjectAccessResponse response =
                projectAccessService.getInternalProjectAccess(projectId, memberId);

        assertThat(response.orgRole()).isEqualTo("MEMBER");
        assertThat(response.projectRole()).isNull();
    }

    @Test
    @DisplayName("internal access - missing project returns 404")
    void getInternalProjectAccess_projectNotFound_throwsResourceNotFound() {
        when(projectRepository.findById(projectId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectAccessService.getInternalProjectAccess(projectId, memberId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("internal member lookup - active member returns user and role")
    void getInternalProjectMember_activeMember_returnsMemberResponse() {
        ProjectMember member = projectMember(memberId, ProjectMember.ProjectMemberStatus.ACTIVE,
                ProjectMember.ProjectMemberRole.VIEWER);
        when(projectRepository.existsById(projectId)).thenReturn(true);
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, memberId))
                .thenReturn(Optional.of(member));

        InternalProjectMemberResponse response =
                projectAccessService.getInternalProjectMember(projectId, memberId);

        assertThat(response.userId()).isEqualTo(memberId);
        assertThat(response.role()).isEqualTo("VIEWER");
    }

    @Test
    @DisplayName("internal member lookup - removed or missing member returns 404")
    void getInternalProjectMember_removedMember_throwsResourceNotFound() {
        ProjectMember member = projectMember(memberId, ProjectMember.ProjectMemberStatus.REMOVED,
                ProjectMember.ProjectMemberRole.MEMBER);
        when(projectRepository.existsById(projectId)).thenReturn(true);
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, memberId))
                .thenReturn(Optional.of(member));

        assertThatThrownBy(() -> projectAccessService.getInternalProjectMember(projectId, memberId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("internal member lookup - missing project returns 404")
    void getInternalProjectMember_projectNotFound_throwsResourceNotFound() {
        when(projectRepository.existsById(projectId)).thenReturn(false);

        assertThatThrownBy(() -> projectAccessService.getInternalProjectMember(projectId, memberId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private ProjectMember projectMember(UUID userId,
                                        ProjectMember.ProjectMemberStatus status,
                                        ProjectMember.ProjectMemberRole role) {
        ProjectMember member = new ProjectMember();
        member.setId(UUID.randomUUID());
        member.setProjectId(projectId);
        member.setUserId(userId);
        member.setStatus(status);
        member.setRole(role);
        return member;
    }

    @Test
    @DisplayName("requireProjectAccess - org owner (không phải project member) trả context, projectRole null")
    void requireProjectAccess_orgOwner_returnsContextWithNullProjectRole() {
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, ownerId))
                .thenReturn(Optional.of(new OrgMembership("ORGANIZATION_OWNER", "ACTIVE")));
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, ownerId))
                .thenReturn(Optional.empty());

        ProjectAccessContext context = projectAccessService.requireProjectAccess(projectId, ownerId);

        assertThat(context.project().getId()).isEqualTo(projectId);
        assertThat(context.orgRole()).isEqualTo("ORGANIZATION_OWNER");
        assertThat(context.projectRole()).isNull();
        verify(projectRepository).findById(projectId);
        verify(organizationGateway).getMember(orgId, ownerId);
        verify(projectMemberRepository).findByProjectIdAndUserId(projectId, ownerId);
    }

    @Test
    @DisplayName("requireProjectAccess - thành viên ACTIVE project trả context kèm projectRole")
    void requireProjectAccess_activeProjectMember_returnsContextWithProjectRole() {
        ProjectMember member = new ProjectMember();
        member.setId(UUID.randomUUID());
        member.setProjectId(projectId);
        member.setUserId(memberId);
        member.setRole(ProjectMember.ProjectMemberRole.PROJECT_MANAGER);
        member.setStatus(ProjectMember.ProjectMemberStatus.ACTIVE);

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, memberId))
                .thenReturn(Optional.of(new OrgMembership("MEMBER", "ACTIVE")));
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, memberId))
                .thenReturn(Optional.of(member));

        ProjectAccessContext context = projectAccessService.requireProjectAccess(projectId, memberId);

        assertThat(context.project().getId()).isEqualTo(projectId);
        assertThat(context.orgRole()).isEqualTo("MEMBER");
        assertThat(context.projectRole()).isEqualTo("PROJECT_MANAGER");
    }

    @Test
    @DisplayName("requireProjectAccess - thành viên org nhưng không phải project member -> 404")
    void requireProjectAccess_orgMemberNotProjectMember_throwsResourceNotFound() {
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, memberId))
                .thenReturn(Optional.of(new OrgMembership("MEMBER", "ACTIVE")));
        when(projectMemberRepository.findByProjectIdAndUserId(projectId, memberId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectAccessService.requireProjectAccess(projectId, memberId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("requireProjectAccess - user không phải thành viên org của project -> 403 (IDOR)")
    void requireProjectAccess_notOrgMember_throwsAccessDenied() {
        // project thuộc orgId, outsiderId không phải thành viên orgId
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, outsiderId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectAccessService.requireProjectAccess(projectId, outsiderId))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("requireProjectAccess - project không tồn tại -> 403 (tránh dò id)")
    void requireProjectAccess_projectNotFound_throwsAccessDenied() {
        when(projectRepository.findById(projectId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectAccessService.requireProjectAccess(projectId, ownerId))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("requireProjectAccess - thành viên org nhưng trạng thái không ACTIVE -> 403")
    void requireProjectAccess_orgMemberInactive_throwsAccessDenied() {
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(organizationGateway.getMember(orgId, memberId))
                .thenReturn(Optional.of(new OrgMembership("MEMBER", "INACTIVE")));

        assertThatThrownBy(() -> projectAccessService.requireProjectAccess(projectId, memberId))
                .isInstanceOf(AccessDeniedException.class);
    }
}
