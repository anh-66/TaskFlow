package com.taskflow.auth.security;

import com.taskflow.auth.exception.AuthenticationException;
import com.taskflow.auth.service.AdminAccessService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.UUID;

@Component
public class AdminAccessInterceptor implements HandlerInterceptor {
    private final AdminAccessService adminAccessService;

    public AdminAccessInterceptor(AdminAccessService adminAccessService) {
        this.adminAccessService = adminAccessService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Object principal = org.springframework.security.core.context.SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();
        if (!(principal instanceof Jwt)) {
            throw new AuthenticationException("A valid access token is required");
        }
        Jwt jwt = (Jwt) principal;
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getClaimAsString("userId"));
        } catch (RuntimeException ex) {
            throw new AuthenticationException("Access token does not contain a valid userId");
        }
        adminAccessService.requireAdmin(userId);
        return true;
    }
}
