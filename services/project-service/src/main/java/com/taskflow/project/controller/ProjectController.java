package com.taskflow.project.controller;

import com.taskflow.project.dto.ProjectMemberRequest;
import com.taskflow.project.dto.ProjectMemberResponse;
import com.taskflow.project.dto.ProjectMemberRoleUpdate;
import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.dto.ProjectUpdateRequest;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.service.ProjectAccessService;
import com.taskflow.project.service.ProjectService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.List;

@RestController
@RequestMapping("/api/v1/projects")
@Tag(name = "Projects", description = "Project details, lifecycle, and project membership")
@SecurityRequirement(name = "bearerAuth")
public class ProjectController {

    private final ProjectService projectService;
    private final ProjectAccessService projectAccessService;

    public ProjectController(ProjectService projectService, ProjectAccessService projectAccessService) {
        this.projectService = projectService;
        this.projectAccessService = projectAccessService;
    }

    @GetMapping("/ping")
    @Operation(summary = "Check Project Service API")
    public String ping() {
        return "pong";
    }

    /**
     * Lấy chi tiết một project theo id.
     *
     * <p>Chống IDOR qua {@link ProjectService#getProjectById(UUID, UUID)} ->
     * {@link com.taskflow.project.service.ProjectAccessService#requireProjectAccess(UUID, UUID)}
     * với 5 bước: xác thực -> project tồn tại -> lấy organizationId -> thành viên ACTIVE org
     * -> Owner org hoặc thành viên ACTIVE project.
     *
     * @param jwt JWT từ authentication server (claims: sub=userId, email).
     * @param id  định danh project (từ path).
     * @return ProjectResponse kèm {@code myProjectRole}.
     */
    @GetMapping("/{id}")
    @Operation(summary = "Get a project")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Project returned"),
            @ApiResponse(responseCode = "403", description = "User is not an active member of the organization"),
            @ApiResponse(responseCode = "404", description = "Project is not visible to this user")
    })
    public ProjectResponse getProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        UUID userId = extractUserIdFromJwt(jwt);
        return projectService.getProjectById(id, userId);
    }

    /**
     * Cập nhật một phần project (PATCH).
     * <p>Quyền: PROJECT_MANAGER của project hoặc Owner của organization.
     * Project đã ARCHIVED không được sửa (422). {@code status} chỉ cho phép {@code ACTIVE} (422).</p>
     *
     * @param jwt     JWT từ authentication server (claims: sub=userId, email).
     * @param id      định danh project (từ path).
     * @param request các trường muốn cập nhật (chỉ trường không-null được áp dụng).
     * @return ProjectResponse kèm {@code myProjectRole}.
     */
    @PatchMapping("/{id}")
    @Operation(summary = "Update a project")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Project updated"),
            @ApiResponse(responseCode = "403", description = "Requires project manager or organization owner"),
            @ApiResponse(responseCode = "404", description = "Project not found"),
            @ApiResponse(responseCode = "422", description = "Project state does not allow this update")
    })
    public ProjectResponse updateProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ProjectUpdateRequest request) {
        UUID userId = extractUserIdFromJwt(jwt);
        return projectService.updateProject(id, userId, request);
    }

    /**
     * Archive project (POST {@code /{id}/archive}). Idempotent: archive hai lần không báo lỗi.
     * <p>Quyền: PROJECT_MANAGER của project hoặc Owner của organization.</p>
     *
     * @param jwt JWT từ authentication server (claims: sub=userId, email).
     * @param id  định danh project (từ path).
     * @return ProjectResponse kèm {@code myProjectRole}.
     */
    @PostMapping("/{id}/archive")
    @Operation(summary = "Archive a project")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Project archived"),
            @ApiResponse(responseCode = "403", description = "Requires project manager or organization owner"),
            @ApiResponse(responseCode = "404", description = "Project not found")
    })
    public ProjectResponse archiveProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        UUID userId = extractUserIdFromJwt(jwt);
        return projectService.archiveProject(id, userId);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a project (Organization Owner only)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Project deleted"),
            @ApiResponse(responseCode = "403", description = "Only organization owner can delete project"),
            @ApiResponse(responseCode = "404", description = "Project not found")
    })
    public ResponseEntity<Void> deleteProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        UUID userId = extractUserIdFromJwt(jwt);
        projectService.deleteProject(id, userId);
        return ResponseEntity.noContent().build();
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

    /* ==================== GET /{id}/members ==================== */

    /**
     * Lấy danh sách thành viên của project.
     * <p>
     * Quyền: bất kỳ user nào có quyền truy cập project (qua requireProjectAccess) đều có thể xem.
     * <p>
     * Response: danh sách {userId, role, status, joinedAt}.
     */
    @GetMapping("/{id}/members")
    @Operation(summary = "List project members")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Members returned"),
            @ApiResponse(responseCode = "403", description = "User cannot access this project"),
            @ApiResponse(responseCode = "404", description = "Project not found")
    })
    public List<ProjectMemberResponse> getProjectMembers(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        UUID userId = extractUserIdFromJwt(jwt);
        // requireProjectAccess đảm bảo user có quyền truy cập project
        projectAccessService.requireProjectAccess(id, userId);
        return projectService.getProjectMembers(id);
    }

    /* ==================== POST /{id}/members ==================== */

    /**
     * Thêm thành viên mới vào project.
     * <p>
     * Quyền: chỉ PROJECT_MANAGER của project hoặc Owner của organization mới được.
     * <p>
     * Quy tắc:
     * <ul>
     *   <li>Người dùng phải là thành viên ACTIVE của organization (kiểm tra qua OrganizationGateway).</li>
     *   <li>Nếu đã là thành viên ACTIVE -> 409 Conflict.</li>
     *   <li>Nếu đã REMOVED -> kích hoạt lại.</li>
     *   <li>Người ngoài org -> 422.</li>
     * </ul>
     * <p>
     * @param jwt JWT từ authentication server (claims: sub=userId, email).
     * @param id   định danh project (từ path).
     * @param request body chứa userId và role.
     * @return ProjectMemberResponse kèm thông tin đã thêm.
     */
    @PostMapping("/{id}/members")
    @Operation(summary = "Add a project member")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Member added"),
            @ApiResponse(responseCode = "403", description = "Requires project manager or organization owner"),
            @ApiResponse(responseCode = "409", description = "User is already a project member"),
            @ApiResponse(responseCode = "422", description = "User is not an active organization member")
    })
    public ProjectMemberResponse addProjectMember(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ProjectMemberRequest request) {
        UUID userId = extractUserIdFromJwt(jwt);
        return projectService.addProjectMember(id, userId, request.userId(), request.role());
    }

    /* ==================== PATCH /{id}/members/{userId} ==================== */

    /**
     * Đổi role của thành viên trong project.
     * <p>
     * Quyền: chỉ PROJECT_MANAGER của project hoặc Owner của organization mới được.
     * <p>
     * Quy tắc: không được hạ quyền PM cuối cùng.
     * <p>
     * @param jwt JWT từ authentication server (claims: sub=userId, email).
     * @param id   định danh project (từ path).
     * @param userId định danh người dùng cần đổi role (từ path).
     * @param request body chứa vai trò mới (PROJECT_MANAGER / MEMBER / VIEWER).
     * @return ProjectMemberResponse kèm thông tin sau khi đổi.
     */
    @PatchMapping("/{id}/members/{userId}")
    @Operation(summary = "Change a project member role")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Member role updated"),
            @ApiResponse(responseCode = "403", description = "Requires project manager or organization owner"),
            @ApiResponse(responseCode = "404", description = "Project member not found"),
            @ApiResponse(responseCode = "422", description = "Cannot remove the last project manager")
    })
    public ProjectMemberResponse updateProjectMemberRole(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable UUID userId,
            @Valid @RequestBody ProjectMemberRoleUpdate request) {
        UUID callerId = extractUserIdFromJwt(jwt);
        return projectService.updateProjectMemberRole(id, callerId, userId, request.role());
    }

    /* ==================== DELETE /{id}/members/{userId} ==================== */

    /**
     * Xóa mềm thành viên khỏi project (set status = REMOVED).
     * <p>
     * Quyền: chỉ PROJECT_MANAGER của project hoặc Owner của organization mới được.
     * <p>
     * Quy tắc: không được xóa PM cuối cùng (422).
     * <p>
     * @param jwt JWT từ authentication server (claims: sub=userId, email).
     * @param id   định danh project (từ path).
     * @param userId định danh người dùng cần xóa (từ path).
     * @return ResponseEntity 204 No Content khi xóa thành công.
     */
    @DeleteMapping("/{id}/members/{userId}")
    @Operation(summary = "Remove a project member")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Member removed"),
            @ApiResponse(responseCode = "403", description = "Requires project manager or organization owner"),
            @ApiResponse(responseCode = "404", description = "Project member not found"),
            @ApiResponse(responseCode = "422", description = "Cannot remove the last project manager")
    })
    public ResponseEntity<Void> removeProjectMember(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable UUID userId) {
        UUID callerId = extractUserIdFromJwt(jwt);
        projectService.removeProjectMember(id, callerId, userId);
        return ResponseEntity.noContent().build();
    }
}
