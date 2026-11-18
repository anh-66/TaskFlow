package com.taskflow.project.client;

import com.taskflow.project.dto.OrgMembership;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

/**
 * Feign client dùng để gọi GET /internal/organizations/{orgId}/members/{userId}
 * của Organization Service từ Project Service.
 *
 * <p>Quy tắc bảo mật:
 * <ul>
 *   <li>Tất cả request đều đi qua {@link OrganizationFeignConfiguration} (header {@code X-Internal-Token}).</li>
 *   <li>404 được tokenize thành {@code null} bằng {@link OrganizationMembershipDecoder} và {@link OrganizationServiceErrorDecoder}.</li>
 *   <li>Lỗi mạng / 5xx / timeout được ném {@link com.taskflow.common.exception.ServiceUnavailableException}.</li>
 * </ul>
 */
@FeignClient(
        name = "organization-service",
        url = "${organization-service.url}",
        configuration = OrganizationFeignConfiguration.class,
        dismiss404 = true
)
public interface OrganizationClient {

    @GetMapping("/internal/organizations/{orgId}/members/{userId}")
    OrgMembership getMember(@PathVariable UUID orgId, @PathVariable UUID userId);
}
