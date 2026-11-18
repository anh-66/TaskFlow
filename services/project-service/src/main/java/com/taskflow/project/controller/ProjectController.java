package com.taskflow.project.controller;

import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.dto.ProjectUpdateRequest;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.service.ProjectService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @GetMapping("/ping")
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
    public ProjectResponse archiveProject(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        UUID userId = extractUserIdFromJwt(jwt);
        return projectService.archiveProject(id, userId);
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