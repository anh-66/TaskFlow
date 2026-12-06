package com.taskflow.support.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.taskflow.common.exception.ServiceUnavailableException;
import com.taskflow.support.client.AuthClient;
import com.taskflow.support.client.PlatformRoleResponse;
import feign.FeignException;
import feign.RetryableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Service
public class SupportAccessService {
    private final AuthClient authClient;
    private final String internalApiToken;
    private final Cache<UUID, Boolean> adminAccessCache = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofSeconds(60))
            .maximumSize(10_000)
            .build();

    public SupportAccessService(
            @Lazy AuthClient authClient,
            @Value("${taskflow.internal-api-token:}") String internalApiToken) {
        this.authClient = authClient;
        this.internalApiToken = internalApiToken;
    }

    public void requireAdmin(UUID userId) {
        Boolean isAdmin = adminAccessCache.getIfPresent(userId);
        if (isAdmin == null) {
            isAdmin = fetchAdminAccess(userId);
            adminAccessCache.put(userId, isAdmin);
        }
        if (!isAdmin) {
            throw new AccessDeniedException("Administrator access is required");
        }
    }

    private boolean fetchAdminAccess(UUID userId) {
        try {
            PlatformRoleResponse user = authClient.getPlatformRole(userId, internalApiToken);
            return "SYSTEM_ADMIN".equals(user.platformRole()) && "ACTIVE".equals(user.status());
        } catch (RetryableException exception) {
            throw new ServiceUnavailableException("Auth Service is unavailable", exception);
        } catch (FeignException exception) {
            if (exception.status() == 404) {
                return false;
            }
            if (exception.status() >= 500 || exception.status() == -1) {
                throw new ServiceUnavailableException("Auth Service is unavailable", exception);
            }
            throw new ServiceUnavailableException("Auth Service rejected the internal role request", exception);
        }
    }
}
