package com.taskflow.project.service;

import com.taskflow.project.client.NotificationClient;
import com.taskflow.project.dto.NotificationEventRequest;
import com.taskflow.project.dto.ProjectMemberRequest;
import com.taskflow.project.dto.ProjectMemberResponse;
import com.taskflow.project.dto.OrgMembership;
import com.taskflow.project.dto.ProjectRequest;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.dto.ProjectUpdateRequest;
import com.taskflow.project.entity.OrgRole;
import com.taskflow.project.entity.Project;
import com.taskflow.project.entity.ProjectMember;
import com.taskflow.project.entity.Project.Priority;
import com.taskflow.project.entity.ProjectMember.ProjectMemberRole;
import com.taskflow.project.entity.ProjectMember.ProjectMemberStatus;
import com.taskflow.project.entity.ProjectStatus;
import com.taskflow.project.exception.ProjectBusinessException;
import com.taskflow.project.exception.ProjectConflictException;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.gateway.OrganizationGateway;
import com.taskflow.project.repository.ProjectMemberRepository;
import com.taskflow.project.repository.ProjectRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service chứa nghiệp vụ project.
 */
@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final OrganizationGateway organizationGateway;
    private final ProjectAccessService projectAccessService;
    private final NotificationClient notificationClient;

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository,
            OrganizationGateway organizationGateway,
            ProjectAccessService projectAccessService,
            NotificationClient notificationClient) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.organizationGateway = organizationGateway;
        this.projectAccessService = projectAccessService;
        this.notificationClient = notificationClient;
    }

    @Transactional
    public ProjectResponse createProject(UUID orgId, UUID createdBy, String name,
                                         String description, Priority priority,
                                         LocalDateTime startDate, LocalDateTime endDate) {

        Project project = new Project();
        project.setName(name);
        project.setDescription(description);
        project.setPriority(priority);
        project.setStartDate(startDate);
        project.setEndDate(endDate);
        project.setOrganizationId(orgId);
        project.setCreatedBy(createdBy);

        projectRepository.save(project);

        ProjectMember creatorMember = new ProjectMember();
        creatorMember.setProjectId(project.getId());
        creatorMember.setUserId(createdBy);
        creatorMember.setRole(ProjectMemberRole.PROJECT_MANAGER);
        creatorMember.setStatus(ProjectMember.ProjectMemberStatus.ACTIVE);

        projectMemberRepository.save(creatorMember);

        return ProjectResponse.from(project);
    }

    @Transactional(readOnly = true)
    public ProjectResponse getProjectById(UUID projectId, UUID userId) {
        // Kiểm tra 5 bước quyền truy cập và nhận ngữ cảnh {project, orgRole, projectRole}.
        ProjectAccessContext context = projectAccessService.requireProjectAccess(projectId, userId);
        Project project = context.project();

        ProjectResponse response = ProjectResponse.from(project);
        // Gán myProjectRole đã được xác định trong quá trình kiểm tra quyền truy cập.
        return new ProjectResponse(
                response.id(),
                response.name(),
                response.description(),
                response.priority(),
                response.startDate(),
                response.endDate(),
                response.organizationId(),
                response.createdBy(),
                response.createdAt(),
                response.updatedAt(),
                response.status(),
                context.projectRole()
        );
    }

    @Transactional(readOnly = true)
    public ProjectResponse getInternalProject(UUID projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found: " + projectId));
        return ProjectResponse.from(project);
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> getInternalProjectsByOrganization(UUID organizationId) {
        return projectRepository.findAllByOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<com.taskflow.project.dto.InternalProjectMemberResponse> getInternalProjectMembers(UUID projectId) {
        return projectMemberRepository.findByProjectIdAndStatus(
                        projectId, ProjectMember.ProjectMemberStatus.ACTIVE).stream()
                .map(member -> new com.taskflow.project.dto.InternalProjectMemberResponse(
                        member.getUserId(), member.getRole().name()))
                .toList();
    }

    /**
     * Cập nhật một phần project (PATCH).
     * <p>Quyền: PROJECT_MANAGER của project hoặc Owner của organization.
     * Project đã ARCHIVED không được sửa (422). {@code status} chỉ cho phép {@code ACTIVE} (422 nếu khác).</p>
     */
    @Transactional
    public ProjectResponse updateProject(UUID projectId, UUID userId, ProjectUpdateRequest request) {
        ProjectAccessContext context = projectAccessService.requireProjectAccess(projectId, userId);

        // Kiểm tra quyền quản lý: PROJECT_MANAGER hoặc Owner org
        boolean isProjectManager = "PROJECT_MANAGER".equals(context.projectRole());
        boolean isOrgOwner = OrgRole.ORGANIZATION_OWNER.name().equalsIgnoreCase(context.orgRole());
        if (!isProjectManager && !isOrgOwner) {
            throw new AccessDeniedException(
                    "Chỉ PROJECT_MANAGER của project hoặc Owner tổ chức mới được sửa project");
        }

        Project project = context.project();

        // Project đã archive không cho sửa bất kỳ trường nào
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectBusinessException("Không thể sửa project đã được archive");
        }

        // Áp dụng cập nhật một phần (chỉ trường không-null)
        if (request.name() != null) {
            project.setName(request.name());
        }
        if (request.description() != null) {
            project.setDescription(request.description());
        }
        if (request.priority() != null) {
            project.setPriority(request.priority());
        }
        if (request.startDate() != null) {
            project.setStartDate(request.startDate());
        }
        if (request.endDate() != null) {
            project.setEndDate(request.endDate());
        }

        // status chỉ cho phép ACTIVE
        if (request.status() != null) {
            if (!"ACTIVE".equalsIgnoreCase(request.status())) {
                throw new ProjectBusinessException("Chỉ cho phép thiết lập status = ACTIVE");
            }
            project.setStatus(ProjectStatus.ACTIVE);
        }

        projectRepository.save(project);
        return buildProjectResponse(project, context.projectRole());
    }

    /**
     * Archive project (POST {@code /{id}/archive}). Idempotent: archive hai lần không báo lỗi.
     * <p>Quyền: PROJECT_MANAGER của project hoặc Owner của organization.</p>
     */
    @Transactional
    public ProjectResponse archiveProject(UUID projectId, UUID userId) {
        ProjectAccessContext context = projectAccessService.requireProjectAccess(projectId, userId);

        boolean isProjectManager = "PROJECT_MANAGER".equals(context.projectRole());
        boolean isOrgOwner = OrgRole.ORGANIZATION_OWNER.name().equalsIgnoreCase(context.orgRole());
        if (!isProjectManager && !isOrgOwner) {
            throw new AccessDeniedException(
                    "Chỉ PROJECT_MANAGER của project hoặc Owner tổ chức mới được archive project");
        }

        Project project = context.project();

        // Đã archive thì idempotent: trả về trạng thái hiện tại, không lỗi
        if (project.getStatus() == ProjectStatus.ARCHIVED) {
            return buildProjectResponse(project, context.projectRole());
        }

        project.setStatus(ProjectStatus.ARCHIVED);
        projectRepository.save(project);
        return buildProjectResponse(project, context.projectRole());
    }

    /**
     * Xóa vĩnh viễn project khỏi tổ chức.
     * <p>Quyền: chỉ chủ tổ chức (ORGANIZATION_OWNER) mới được phép xóa.</p>
     */
    @Transactional
    public void deleteProject(UUID projectId, UUID userId) {
        ProjectAccessContext context = projectAccessService.requireProjectAccess(projectId, userId);

        boolean isOrgOwner = OrgRole.ORGANIZATION_OWNER.name().equalsIgnoreCase(context.orgRole());
        if (!isOrgOwner) {
            throw new AccessDeniedException("Chỉ chủ tổ chức mới có quyền xóa dự án");
        }

        projectMemberRepository.deleteByProjectId(projectId);
        projectRepository.delete(context.project());
    }

    private ProjectResponse buildProjectResponse(Project project, String projectRole) {
        ProjectResponse response = ProjectResponse.from(project);
        return new ProjectResponse(
                response.id(),
                response.name(),
                response.description(),
                response.priority(),
                response.startDate(),
                response.endDate(),
                response.organizationId(),
                response.createdBy(),
                response.createdAt(),
                response.updatedAt(),
                response.status(),
                projectRole
        );
    }

    /**
     * Lấy danh sách project của organization với phân trang và lọc status.
     *
     * <p>Quy tắc phân quyền:</p>
     * <ul>
     *   <li><b>Owner</b>: thấy tất cả project của org. {@code myProjectRole} = {@code null} nếu owner
     *   không tham gia trực tiếp vào project (không có bản ghi project_members).</li>
     *   <li><b>Member</b>: chỉ thấy project mình là thành viên (role ACTIVE). {@code myProjectRole}
     *   luôn là role của user trong project đó.</li>
     * </ul>
     *
     * <p>Chống N+1: chỉ発行 2 truy vấn SQL — 1 truy vấn lấy trang project, 1 truy vấn batch lấy
     * project_members của user cho các project trong trang (dùng {@code IN} clause).</p>
     *
     * @param orgId   định danh organization (từ path).
     * @param userId  định danh user hiện tại (từ JWT claim sub).
     * @param orgRole vai trò của user trong organization (ORGANIZATION_OWNER / MEMBER).
     * @param status  lọc theo trạng thái project (có thể null = không lọc).
     * @param pageable thông tin phân trang (page, size, sort).
     * @return Page<ProjectResponse> kèm {@code myProjectRole}.
     */
    @Transactional(readOnly = true)
    public Page<ProjectResponse> getProjects(
            UUID orgId,
            UUID userId,
            String orgRole,
            ProjectStatus status,
            Pageable pageable) {

        boolean isOwner = "ORGANIZATION_OWNER".equalsIgnoreCase(orgRole);

        Page<Project> projectPage;
        List<UUID> projectIds;

        if (isOwner) {
            // Owner: thấy tất cả project của org (có lọc status nếu được chỉ định)
            projectPage = (status != null)
                    ? projectRepository.findByOrganizationIdAndStatus(orgId, status, pageable)
                    : projectRepository.findByOrganizationId(orgId, pageable);
        } else {
            // Member: chỉ thấy project mình là thành viên ACTIVE
            List<ProjectMember> userMemberships = projectMemberRepository.findByUserIdAndStatus(
                    userId, ProjectMember.ProjectMemberStatus.ACTIVE);
            projectIds = userMemberships.stream()
                    .map(ProjectMember::getProjectId)
                    .distinct()
                    .toList();

            if (projectIds.isEmpty()) {
                return Page.empty(pageable);
            }

            projectPage = (status != null)
                    ? projectRepository.findByIdInAndOrganizationIdAndStatus(projectIds, orgId, status, pageable)
                    : projectRepository.findByIdInAndOrganizationId(projectIds, orgId, pageable);
        }

        projectIds = projectPage.getContent().stream()
                .map(Project::getId)
                .toList();

        // Batch load project_members của user cho các project trong trang (1 truy vấn, không N+1)
        Map<UUID, ProjectMemberRole> roleMap;
        if (projectIds.isEmpty()) {
            roleMap = Map.of();
        } else {
            List<ProjectMember> memberships = projectMemberRepository.findByProjectIdInAndUserIdAndStatus(
                    projectIds, userId, ProjectMember.ProjectMemberStatus.ACTIVE);
            roleMap = memberships.stream()
                    .collect(Collectors.toMap(
                            ProjectMember::getProjectId,
                            ProjectMember::getRole,
                            (existing, replacement) -> existing
                    ));
        }

        return projectPage.map(project -> {
            ProjectMemberRole memberRole = roleMap.get(project.getId());
            // Owner không tham gia trực tiếp => myProjectRole = null
            String myProjectRole = (memberRole != null) ? memberRole.name() : null;

            ProjectResponse response = ProjectResponse.from(project);
            // Tạo bản mới với myProjectRole đã điền (record là immutable)
            return new ProjectResponse(
                    response.id(), response.name(), response.description(),
                    response.priority(), response.startDate(), response.endDate(),
                    response.organizationId(), response.createdBy(),
                    response.createdAt(), response.updatedAt(),
                    response.status(), myProjectRole
            );
        });
    }

    /* ==================== Helper ==================== */

    private boolean isValidRole(String role) {
        try {
            ProjectMemberRole.valueOf(role.toUpperCase());
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /* ==================== GET /{id}/members ==================== */

    /**
     * Lấy danh sách thành viên của project (có cả ACTIVE và REMOVED).
     * Dùng cho GET /api/v1/projects/{id}/members.
     * <p>
     * Quyền: bất kỳ user nào có quyền truy cập project (qua {@link ProjectAccessService#requireProjectAccess}) đều có thể xem.
     */
    @Transactional(readOnly = true)
    public List<ProjectMemberResponse> getProjectMembers(UUID projectId) {
        List<ProjectMember> members = projectMemberRepository.findByProjectId(projectId);
        return members.stream()
                .map(member -> new ProjectMemberResponse(
                        member.getUserId(),
                        member.getRole().name(),
                        member.getStatus().name(),
                        member.getJoinedAt()))
                .collect(Collectors.toList());
    }

    /* ==================== POST /{id}/members ==================== */

    /**
     * Thêm thành viên mới cho project. Phân quyền: chỉ PROJECT_MANAGER của project
     * hoặc Owner của organization mới được thực hiện.
     * <p>
     * Quy tắc:
     * <ul>
     *   <li>User phải là thành viên ACTIVE của organization (kiểm tra qua OrganizationGateway).</li>
     *   <li>Nếu user đã tồn tại trong project với status ACTIVE -> 409 Conflict.</li>
     *   <li>Nếu user đã tồn tại với status REMOVED -> kích hoạt lại (update role).</li>
     *   <li>Không được thêm userId không nằm trong tổ chức (422).</li>
     * </ul>
     */
    @Transactional
    public ProjectMemberResponse addProjectMember(
            UUID projectId, UUID userId, UUID userIdToAdd, String role) {

        // Bước 1: Kiểm tra quyền (PM của project hoặc Owner org)
        ProjectAccessContext context = projectAccessService.requireProjectAccess(projectId, userId);
        boolean isProjectManager = "PROJECT_MANAGER".equals(context.projectRole());
        boolean isOrgOwner = OrgRole.ORGANIZATION_OWNER.name().equalsIgnoreCase(context.orgRole());
        if (!isProjectManager && !isOrgOwner) {
            throw new AccessDeniedException("Chỉ PROJECT_MANAGER của project hoặc Owner tổ chức mới được thêm thành viên");
        }

        // Bước 2: Xác thực user thêm vào là thành viên ACTIVE của tổ chức
        UUID orgId = context.project().getOrganizationId();
        Optional<OrgMembership> membershipOpt = organizationGateway.getMember(orgId, userIdToAdd);
        if (membershipOpt.isEmpty() || !"ACTIVE".equalsIgnoreCase(membershipOpt.get().status())) {
            throw new ProjectBusinessException("Người dùng phải là thành viên hoạt động của tổ chức");
        }

        // Bước 3: Kiểm tra trùng lặp
        boolean exists = projectMemberRepository.existsByProjectIdAndUserId(projectId, userIdToAdd);
        if (exists) {
            ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userIdToAdd)
                    .orElseThrow(() -> new ResourceNotFoundException("Project member not found"));
            if (member.getStatus() == ProjectMember.ProjectMemberStatus.ACTIVE) {
                throw new ProjectConflictException("Người dùng đã là thành viên của project");
            }
            // Nếu đã REMOVED thì kích hoạt lại (update role)
            member.setStatus(ProjectMember.ProjectMemberStatus.ACTIVE);
            member.setRole(ProjectMemberRole.valueOf(role.toUpperCase()));
            projectMemberRepository.save(member);

            // Sau khi lưu, lấy lại bản ghi để trả về
            ProjectMember saved = projectMemberRepository.findById(member.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Project member not found"));
            notifyProjectMemberAdded(context.project(), userIdToAdd, userId);
            return new ProjectMemberResponse(
                    saved.getUserId(), saved.getRole().name(), saved.getStatus().name(), saved.getJoinedAt()
            );
        } else {
            ProjectMember newMember = new ProjectMember();
            newMember.setProjectId(projectId);
            newMember.setUserId(userIdToAdd);
            newMember.setRole(ProjectMemberRole.valueOf(role.toUpperCase()));
            newMember.setStatus(ProjectMember.ProjectMemberStatus.ACTIVE);
            projectMemberRepository.save(newMember);

            ProjectMember saved = projectMemberRepository.findById(newMember.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Project member not found"));
            notifyProjectMemberAdded(context.project(), userIdToAdd, userId);
            return new ProjectMemberResponse(
                    saved.getUserId(), saved.getRole().name(), saved.getStatus().name(), saved.getJoinedAt()
            );
        }
    }

    private void notifyProjectMemberAdded(Project project, UUID recipientUserId, UUID actorUserId) {
        if (recipientUserId.equals(actorUserId)) {
            return;
        }
        try {
            notificationClient.createEvent(new NotificationEventRequest(
                    recipientUserId,
                    "PROJECT_MEMBER_ADDED",
                    null,
                    null,
                    project.getId(),
                    project.getOrganizationId(),
                    actorUserId,
                    project.getName()));
        } catch (Exception ignored) {
            // Không làm gián đoạn thao tác thêm thành viên nếu notification-service tạm thời lỗi
        }
    }

    /* ==================== PATCH /{id}/members/{userId} ==================== */

    /**
     * Đổi role của thành viên trong project.
     * Phân quyền: chỉ PROJECT_MANAGER của project hoặc Owner org mới được.
     * <p>
     * Quy tắc: không được hạ quyền PM cuối cùng (422).
     */
    @Transactional
    public ProjectMemberResponse updateProjectMemberRole(
            UUID projectId, UUID callerId, UUID userId, String newRole) {

        // Bước 1: Kiểm tra quyền của caller
        ProjectAccessContext context = projectAccessService.requireProjectAccess(projectId, callerId);
        boolean isProjectManager = "PROJECT_MANAGER".equals(context.projectRole());
        boolean isOrgOwner = OrgRole.ORGANIZATION_OWNER.name().equalsIgnoreCase(context.orgRole());
        if (!isProjectManager && !isOrgOwner) {
            throw new AccessDeniedException("Chỉ PROJECT_MANAGER của project hoặc Owner tổ chức mới được đổi role");
        }

        // Bước 2: Tìm thành viên cần đổi role
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found"));

        // Bước 3: Xác thực và chuẩn hóa role
        if (!isValidRole(newRole)) {
            throw new ProjectBusinessException("Vai trò không hợp lệ");
        }
        ProjectMemberRole roleValue = ProjectMemberRole.valueOf(newRole.toUpperCase());

        // Bước 4: Kiểm tra PM cuối cùng
        if (member.getRole() == ProjectMemberRole.PROJECT_MANAGER
                && roleValue != ProjectMemberRole.PROJECT_MANAGER
                && isLastProjectManager(projectId)) {
            throw new ProjectBusinessException("Không thể hạ quyền PM cuối cùng của project");
        }

        // Bước 5: Cập nhật role
        member.setRole(roleValue);
        projectMemberRepository.save(member);

        return new ProjectMemberResponse(
                member.getUserId(),
                member.getRole().name(),
                member.getStatus().name(),
                member.getJoinedAt()
        );
    }

    /* ==================== DELETE /{id}/members/{userId} ==================== */

    /**
     * Xóa mềm thành viên khỏi project (set status = REMOVED).
     * Phân quyền: chỉ PROJECT_MANAGER của project hoặc Owner org mới được.
     * <p>
     * Quy tắc: không được xóa PM cuối cùng (422).
     */

    /**  Helper kiểm tra người dùng hiện tại có phải PM cuối cùng của project không.
     *  @param excludeUserId  pháp người dùng đang làm việc (loại trừ khỏi đếm).
     *  @return true nếu sau khi loại trừ, project không còn PM nào.
     */
    private boolean isLastProjectManager(UUID projectId) {
        long count = projectMemberRepository.countByProjectIdAndRole(
                projectId, ProjectMemberRole.PROJECT_MANAGER);
        return count <= 1;
    }

    /**
     * Đếm số thành viên PROJECT_MANAGER hiện có trong project.
     * Dùng để bảo đảm không xóa PM cuối cùng (422).
     */
    private long countProjectManagers(UUID projectId) {
        return projectMemberRepository.countByProjectIdAndRole(
                projectId, ProjectMember.ProjectMemberRole.PROJECT_MANAGER);
    }

    @Transactional
    public void removeProjectMember(UUID projectId, UUID callerId, UUID userId) {
        // Bước 1: Kiểm tra quyền của caller
        ProjectAccessContext context = projectAccessService.requireProjectAccess(projectId, callerId);
        boolean isProjectManager = "PROJECT_MANAGER".equals(context.projectRole());
        boolean isOrgOwner = OrgRole.ORGANIZATION_OWNER.name().equalsIgnoreCase(context.orgRole());
        if (!isProjectManager && !isOrgOwner) {
            throw new AccessDeniedException("Chỉ PROJECT_MANAGER của project hoặc Owner tổ chức mới được xóa thành viên");
        }

        // Bước 2: Tìm thành viên cần xóa
        ProjectMember member = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Project member not found"));

        // Bước 3: Không được xóa PM cuối cùng
        if (member.getRole() == ProjectMember.ProjectMemberRole.PROJECT_MANAGER) {
            long pmCount = projectMemberRepository.countByProjectIdAndRole(
                    projectId, ProjectMember.ProjectMemberRole.PROJECT_MANAGER);
            if (pmCount <= 1) {
                throw new ProjectBusinessException("Không thể xóa PM cuối cùng của project");
            }
        }

        // Bước 4: Soft delete (set status = REMOVED)
        member.setStatus(ProjectMember.ProjectMemberStatus.REMOVED);
        projectMemberRepository.save(member);
    }
}
