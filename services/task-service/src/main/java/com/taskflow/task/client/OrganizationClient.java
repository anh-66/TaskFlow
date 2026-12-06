package com.taskflow.task.client;

import com.taskflow.task.dto.OrganizationMemberResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@FeignClient(
        name = "organization-service",
        url = "${organization-service.url}",
        configuration = ProjectFeignConfiguration.class,
        dismiss404 = true)
public interface OrganizationClient {

    @GetMapping("/internal/organizations/{orgId}/members/{userId}")
    Optional<OrganizationMemberResponse> getMember(
            @PathVariable("orgId") UUID organizationId,
            @PathVariable UUID userId);

    @GetMapping("/internal/organizations/{orgId}/members")
    List<OrganizationMemberResponse> getMembers(@PathVariable("orgId") UUID organizationId);
}
