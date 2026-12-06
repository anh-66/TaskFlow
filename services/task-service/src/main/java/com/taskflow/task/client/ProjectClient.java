package com.taskflow.task.client;

import com.taskflow.task.dto.ProjectAccessResponse;
import com.taskflow.task.dto.ProjectMemberResponse;
import com.taskflow.task.dto.ProjectSummaryResponse;
import com.taskflow.task.dto.InternalProjectMemberResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

/**
 * Feign client goi Project Service qua cac endpoint /internal/**.
 *
 * <p>Quy tuc bo mat:
 * <ul>
 *   <li>Tat ca request co header {@code X-Internal-Token} (qua {@link ProjectFeignConfiguration}).</li>
 *   <li>404 -> ErrorDecoder tra ve null, Decoder map sang null, client chuyen sang {@link Optional#empty()}.</li>
 *   <li>Loi mang / timeout / 5xx nhem {@link com.taskflow.common.exception.ServiceUnavailableException} (HTTP 503).</li>
 *   <li>Timeout: connect 2s / read 3s. Khong retry vo han.</li>
 * </ul>
 */
@FeignClient(
        name = "project-service",
        url = "${project-service.url}",
        configuration = ProjectFeignConfiguration.class,
        dismiss404 = true
)
public interface ProjectClient {

    @GetMapping("/internal/projects/{projectId}/access")
    Optional<ProjectAccessResponse> getAccess(
            @PathVariable UUID projectId,
            @RequestParam UUID userId
    );

    @GetMapping("/internal/projects/{projectId}/members/{userId}")
    Optional<ProjectMemberResponse> getMember(
            @PathVariable UUID projectId,
            @PathVariable UUID userId
    );

    @GetMapping("/internal/projects/{projectId}")
    ProjectSummaryResponse getProject(@PathVariable UUID projectId);

    @GetMapping("/internal/projects/organizations/{organizationId}/projects")
    List<ProjectSummaryResponse> getProjectsByOrganization(@PathVariable UUID organizationId);

    @GetMapping("/internal/projects/{projectId}/members")
    List<InternalProjectMemberResponse> getProjectMembers(@PathVariable UUID projectId);
}
