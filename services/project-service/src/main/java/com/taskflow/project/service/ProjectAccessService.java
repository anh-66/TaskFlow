package com.taskflow.project.service;

import com.taskflow.project.dto.InternalProjectAccessResponse;
import com.taskflow.project.dto.InternalProjectMemberResponse;
import com.taskflow.project.dto.OrgMembership;
import com.taskflow.project.entity.OrgRole;
import com.taskflow.project.entity.Project;
import com.taskflow.project.entity.ProjectMember;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.gateway.OrganizationGateway;
import com.taskflow.project.repository.ProjectMemberRepository;
import com.taskflow.project.repository.ProjectRepository;
import com.taskflow.common.exception.ServiceUnavailableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Lớp chứa logic quyền duy nhất cho Project Service.
 *
 * <p>Các phương thức:
 * <ul>
 *   <li>{@link #requireOrgMember(UUID, UUID)}: kiểm tra user là thành viên ACTIVE của org (ném 403 nếu không).</li>
 *   <li>{@link #canCreateProject(String)}: kiểm tra chính sách tạo project theo org role</li>
 * </ul>
 */
@Service
public class ProjectAccessService {

    private static final String ACCESS_DENIED_MESSAGE = "Bạn không có quyền truy cập project này.";

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final OrganizationGateway organizationGateway;

    public ProjectAccessService(
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository,
            OrganizationGateway organizationGateway) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.organizationGateway = organizationGateway;
    }

    /**
     * Returns project and independently resolved organization/project membership roles for an internal caller.
     */
    @Transactional(readOnly = true)
    public InternalProjectAccessResponse getInternalProjectAccess(UUID projectId, UUID userId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        Optional<OrgMembership> orgMembership = organizationGateway.getMember(
                project.getOrganizationId(), userId);
        String orgRole = orgMembership
                .filter(membership -> "ACTIVE".equalsIgnoreCase(membership.status()))
                .map(OrgMembership::role)
                .orElse(null);

        String projectRole = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .filter(member -> member.getStatus() == ProjectMember.ProjectMemberStatus.ACTIVE)
                .map(member -> member.getRole().name())
                .orElse(null);

        return new InternalProjectAccessResponse(
                project.getId(),
                project.getOrganizationId(),
                project.getStatus().name(),
                orgRole,
                projectRole);
    }

    /** Returns an active project member or 404 when the project/user pair is not a member. */
    @Transactional(readOnly = true)
    public InternalProjectMemberResponse getInternalProjectMember(UUID projectId, UUID userId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ResourceNotFoundException("Project not found");
        }

        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .filter(candidate -> candidate.getStatus() == ProjectMember.ProjectMemberStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found"));

        return new InternalProjectMemberResponse(userId, member.getRole().name());
    }

    /**
     * Kiểm tra xem user có phải thành viên hoạt động của organization không.
     *
     * @param orgId định danh tổ chức.
     * @param userId định danh người dùng.
     * @return OrgMembership nếu user là thành viên ACTIVE.
     * @throws org.springframework.security.access.AccessDeniedException nếu user không phải thành viên của org (403).
     * @throws ServiceUnavailableException nếu Organization Service không truy cập được (503).
     */
    @Transactional(readOnly = true)
    public OrgMembership requireOrgMember(UUID orgId, UUID userId) {
        Optional<OrgMembership> membershipOptional;
        try {
            membershipOptional = organizationGateway.getMember(orgId, userId);
        } catch (Exception e) {
            throw new ServiceUnavailableException("Organization service unavailable", e);
        }

        if (membershipOptional.isEmpty()) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "User " + userId + " is not a member of organization " + orgId);
        }

        OrgMembership membership = membershipOptional.get();

        if (!"ACTIVE".equalsIgnoreCase(membership.status())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "User " + userId + " is not an active member of organization " + orgId
                            + " (current status: " + membership.status() + ")");
        }

        return membership;
    }

    /**
     * Kiểm tra xem org role có đủ quyền tạo project không.
     * <p>MVP: hỗ trợ cả ORGANIZATION_OWNER và MEMBER.</p>
     *
     * @param orgRole org role của user (OrgRole.ORGANIZATION_OWNER hoặc OrgRole.MEMBER).
     * @return true nếu có quyền, false nếu không.
     */
    public boolean canCreateProject(String orgRole) {
        if (orgRole == null) {
            return false;
        }
        String upperRole = orgRole.toUpperCase();
        return "ORGANIZATION_OWNER".equals(upperRole) || "MEMBER".equals(upperRole);
    }

    /**
     * Kiểm tra 5 bước quyền truy cập project và trả về ngữ cảnh để các endpoint tái sử dụng.
     *
     * <ol>
     *   <li>Xác thực: {@code userId} phải tồn tại (Spring Security đã bắt buộc JWT trước khi vào controller).</li>
     *   <li>Project tồn tại: nếu không tồn tại, ném 403 (không trả 404) để tránh dò id.</li>
     *   <li>Lấy {@code organizationId} của project.</li>
     *   <li>User là thành viên ACTIVE của organization (qua {@link OrganizationGateway}):
     *       ném 403 nếu không phải thành viên hoặc trạng thái không phải ACTIVE.</li>
     *   <li>User là Owner của organization HOẶC thành viên ACTIVE của project:
     *       nếu là thành viên org nhưng không đủ quyền vào project -> 404.</li>
     * </ol>
     *
     * @return ProjectAccessContext chứa {@code project}, {@code orgRole}, {@code projectRole}.
     * @throws AccessDeniedException (403) nếu không xác thực, project không tồn tại,
     *         hoặc user không phải thành viên org (tất cả trả cùng thông điệp để tránh dò id).
     * @throws ResourceNotFoundException (404) nếu user là thành viên org nhưng không đủ quyền vào project.
     */
    @Transactional(readOnly = true)
    public ProjectAccessContext requireProjectAccess(UUID projectId, UUID userId) {
        // Bước 1: Xác thực (phòng thủ; Spring Security đã đảm bảo JWT hợp lệ trước khi vào controller).
        if (userId == null) {
            throw new AccessDeniedException(ACCESS_DENIED_MESSAGE);
        }

        // Bước 2: Project tồn tại. Không trả 404 khi project không tồn tại -> tránh dò id.
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new AccessDeniedException(ACCESS_DENIED_MESSAGE));

        // Bước 3: Lấy organizationId của project.
        UUID orgId = project.getOrganizationId();

        // Bước 4: User là thành viên ACTIVE của organization (qua OrganizationGateway).
        // Ném AccessDeniedException (403) nếu không phải thành viên hoặc không active.
        OrgMembership orgMembership = requireOrgMember(orgId, userId);
        String orgRole = orgMembership.role();

        // Bước 5: User là Owner của organization HOẶC thành viên ACTIVE của project.
        Optional<ProjectMember> memberOptional =
                projectMemberRepository.findByProjectIdAndUserId(projectId, userId);
        boolean isProjectMember = memberOptional.isPresent()
                && memberOptional.get().getStatus() == ProjectMember.ProjectMemberStatus.ACTIVE;
        String projectRole = isProjectMember ? memberOptional.get().getRole().name() : null;

        boolean isOrgOwner = OrgRole.ORGANIZATION_OWNER.name().equalsIgnoreCase(orgRole);

        if (!isOrgOwner && !isProjectMember) {
            // User là thành viên org (bước 4 đã pass) nhưng không đủ quyền vào project -> 404.
            throw new ResourceNotFoundException("Project not found");
        }

        return new ProjectAccessContext(project, orgRole, projectRole);
    }
}
