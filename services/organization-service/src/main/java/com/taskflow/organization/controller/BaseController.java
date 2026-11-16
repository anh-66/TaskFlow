package com.taskflow.organization.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/**
 * Base class for controllers providing helper to resolve the current user id
 * from the JWT subject issued by Auth Service.
 *
 * <p>The authentication is resolved from the {@link SecurityContextHolder}, which
 * is populated by the OAuth2 Resource Server filter chain before the controller
 * is invoked. This keeps controllers simple and easy to test.
 */
public abstract class BaseController {

    protected UUID currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new IllegalArgumentException("Access token does not contain a valid userId");
        }
        return userIdFrom(jwt);
    }

    protected UUID userIdFrom(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new IllegalArgumentException("Access token does not contain a valid userId");
        }

        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Access token does not contain a valid userId", e);
        }
    }
}
