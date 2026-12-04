package com.taskflow.project.controller;

import com.taskflow.project.dto.OrgMembership;
import com.taskflow.project.dto.ProjectRequest;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.entity.ProjectStatus;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.service.ProjectAccessService;
import com.taskflow.project.service.ProjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Controller cho project liên kết với organization.
 * Base path: {@code /api/v1/organizations}
 */
@RequestMapping("/api/v1/organizations")
@RestController
@Tag(name = "Organization Projects", description = "Create and list projects within an organization")
@SecurityRequirement(name = "bearerAuth")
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
     * <p>Quy trình: xác thực thành viên org -> kiểm tra quyền tạo -> validate -> lưu project
     * -> thêm người tạo vào project_members.</p>
     */
    @PostMapping("/{orgId}/projects")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a project in an organization")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Project created"),
            @ApiResponse(responseCode = "403", description = "User is not an active organization member"),
            @ApiResponse(responseCode = "422", description = "Invalid project dates or organization role")
    })
    public ProjectResponse createProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID orgId,
            @Valid @RequestBody ProjectRequest request) {

        UUID userId = extractUserIdFromJwt(jwt);

        OrgMembership membership = projectAccessService.requireOrgMember(orgId, userId);

        if (!projectAccessService.canCreateProject(membership.role())) {
            throw new AccessDeniedException(
                    "Chỉ chủ tổ chức mới có quyền tạo dự án");
        }

        if (request.endDate().isBefore(request.startDate())) {
            throw new ResourceNotFoundException(
                    "End date must be greater than or equal to start date");
        }

        return projectService.createProject(
                orgId, userId, request.name(), request.description(),
                request.priority(), request.startDate(), request.endDate());
    }

    /**
     * Lấy danh sách project của organization (phân trang, lọc status).
     *
     * <p>Chống IDOR:</p>
     * <ol>
     *   <li>Xác thực JWT (Spring Security).</li>
     *   <li>Tài nguyên organization tồn tại và user là thành viên (qua OrganizationGateway) -> 403 nếu không.</li>
     *   <li>Owner thấy tất cả project của org; Member chỉ thấy project mình là thành viên.</li>
     * </ol>
     *
     * @param jwt     JWT từ authentication server (claims: sub=userId, email).
     * @param orgId   định danh organization (từ path).
     * @param status  lọc theo trạng thái project (ACTIVE / ARCHIVED / CANCELLED; có thể bỏ trống).
     * @param page    số trang (mặc định 0).
     * @param size    kích thước trang (mặc định 10).
     * @return Page<ProjectResponse> kèm {@code myProjectRole}.
     */
    @GetMapping("/{orgId}/projects")
    @Operation(summary = "List projects in an organization")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Page of projects returned"),
            @ApiResponse(responseCode = "400", description = "Invalid pagination or status filter"),
            @ApiResponse(responseCode = "403", description = "User is not an active organization member")
    })
    public Page<ProjectResponse> getProjects(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID orgId,
            @RequestParam(required = false) ProjectStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        UUID userId = extractUserIdFromJwt(jwt);

        // Bước 1: Xác thực user là thành viên ACTIVE của organization (403 nếu không)
        OrgMembership membership = projectAccessService.requireOrgMember(orgId, userId);

        // Bước 2: Phân trang, sắp xếp theo tên project tăng dần
        Pageable pageable = PageRequest.of(page, size, Sort.by("name").ascending());

        // Bước 3: Lấy danh sách project theo quy tắc phân quyền (Owner thấy hết, Member thấy của mình)
        return projectService.getProjects(
                orgId, userId, membership.role(), status, pageable);
    }

    private UUID extractUserIdFromJwt(Jwt jwt) {
        String subject = jwt.getSubject();
        if (subject != null && !subject.isBlank()) {
            try {
                return UUID.fromString(subject);
            } catch (IllegalArgumentException e) {
                String userIdClaim = jwt.getClaimAsString("userId");
                if (userIdClaim != null && !userIdClaim.isBlank()) {
                    return UUID.fromString(userIdClaim);
                }
            }
        }
        throw new ResourceNotFoundException("JWT does not contain a valid user subject");
    }
}
