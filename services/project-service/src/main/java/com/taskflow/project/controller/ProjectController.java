package com.taskflow.project.controller;

import com.taskflow.project.dto.ProjectResponse;
import com.taskflow.project.exception.ResourceNotFoundException;
import com.taskflow.project.service.ProjectService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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