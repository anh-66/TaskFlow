package com.taskflow.project.service;

import com.taskflow.project.dto.ProjectRequest;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.entity.Project;
import com.taskflow.project.entity.ProjectMember;
import com.taskflow.project.entity.Project.Priority;
import com.taskflow.project.entity.ProjectMember.ProjectMemberRole;
import com.taskflow.project.entity.ProjectStatus;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.repository.ProjectRepository;
import com.taskflow.project.repository.ProjectMemberRepository;
import com.taskflow.project.gateway.OrganizationGateway;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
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

    public ProjectService(
            ProjectRepository projectRepository,
            ProjectMemberRepository projectMemberRepository,
            OrganizationGateway organizationGateway,
            ProjectAccessService projectAccessService) {
        this.projectRepository = projectRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.organizationGateway = organizationGateway;
        this.projectAccessService = projectAccessService;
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
}
