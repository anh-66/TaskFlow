package com.taskflow.support.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.UUID;

@FeignClient(
        name = "auth-service",
        url = "${auth-service.url}",
        configuration = AuthClientConfiguration.class)
public interface AuthClient {
    @GetMapping("/internal/users/{id}/platform-role")
    PlatformRoleResponse getPlatformRole(
            @PathVariable("id") UUID userId,
            @RequestHeader("X-Internal-Token") String internalToken);
}
