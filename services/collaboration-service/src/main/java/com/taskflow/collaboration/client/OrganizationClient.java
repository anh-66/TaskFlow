package com.taskflow.collaboration.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.UUID;

@FeignClient(
        name = "organization-service",
        url = "${organization-service.url}",
        configuration = InternalTokenFeignConfiguration.class)
public interface OrganizationClient {

    @GetMapping("/internal/organizations/members/shared")
    boolean shareActiveOrganization(
            @RequestParam UUID firstUserId,
            @RequestParam UUID secondUserId);
}
