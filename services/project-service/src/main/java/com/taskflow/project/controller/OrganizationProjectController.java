package com.taskflow.project.controller;

import com.taskflow.project.dto.ProjectRequest;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.client.OrgMembership;
import com.taskflow.project.service.ProjectAccessService;
import com.taskflow.project.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Controller cho endpoints tổ chức - project.
 * Endpoint: POST /api/v1/organizations/{orgId}/projects
 */
@RestController
@RequestMapping("/api/v1/organizations")
public class OrganizationProjectController {

    private final ProjectAccessService projectAccessService;
    private final ProjectService projectService;

    public OrganizationProjectController(
            ProjectAccessService projectAccessService,
            ProjectService projectService) {
        this.projectAccessService = projectAccessService;
        this.projectService = projectService;
    }

    /**
     * Tạo project mới cho organization.
     * <p>
     * Quy trình:
     * <ol>
     *   <li>Xác thực user là thành viên ACTIVE của organization (qua OrganizationGateway).</li>
     *   <li>Kiểm tra org role cho phép tạo project (ORGANIZATION_OWNER hoặc MEMBER).</li>
     *   <li>Validate request: endDate >= startDate, ngược lại => 422.</li>
     *   <li>Lưu project vào database (organization_id từ path, created_by từ JWT).</li>
     *   <br/>
     *   <li>Trong cùng transaction: thêm người tạo vào project_members với role PROJECT_MANAGER.</li>
     *   <li>Trả về response 201.</li>
     * </ol>
     * </p>
     *
     * @param jwt      JWT từ authentication server (claims: sub=userId, email).
     * @param orgId    định danh organization (từ path).
     * @param request  DTO chứa name, description, priority, startDate, endDate.
     * @return ProjectResponse với status 201.
     * @throws ResourceNotFoundException nếu user không phải thành viên ACTIVE của org (403)
     *                                   hoặc organization service chết (503).
     */
    @PostMapping("/{orgId}/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectResponse createProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID orgId,
            @Valid @RequestBody ProjectRequest request) {

        UUID userId = extractUserIdFromJwt(jwt);

        // Bước 1: Kiểm tra user là thành viên ACTIVE của organization
        OrgMembership membership = projectAccessService.requireOrgMember(orgId, userId);

        // Bước 2: Kiểm tra org role có đủ quyền tạo project không
        if (!projectAccessService.canCreateProject(membership.role())) {
            throw new ResourceNotFoundException(
                    "User role " + membership.role() + " does not have permission to create projects");
        }

        // Bước 3: Validate endDate >= startDate (sai => 422)
        if (request.endDate().isBefore(request.startDate())) {
            throw new ResourceNotFoundException(
                    "End date must be greater than or equal to start date");
        }

        // Bước 4: Tạo project và thêm creator vào project_members (trong cùng transaction)
        return projectService.createProject(
                orgId, userId, request.name(), request.description(),
                request.priority(), request.startDate(), request.endDate());
    }

    private UUID extractUserIdFromJwt(Jwt jwt) {
        String subject = jwt.getSubject();
        if (subject != null && !subject.isBlank()) {
            try {
                return UUID.fromString(subject);
            } catch (IllegalArgumentException e) {
                // fallback: try claim "userId"
                String userIdClaim = jwt.getClaimAsString("userId");
                if (userIdClaim != null && !userIdClaim.isBlank()) {
                    return UUID.fromString(userIdClaim);
                }
            }
        }
        throw new ResourceNotFoundException("JWT does not contain a valid user subject");
    }
}
