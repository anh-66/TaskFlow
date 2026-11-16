package com.taskflow.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.UUID;

public final class CurrentUser {

    private CurrentUser() {
    }

    public static UUID userId() {
        return userId(currentJwt());
    }

    public static String email() {
        String email = currentJwt().getClaimAsString("email");
        if (email == null || email.isBlank()) {
            throw new IllegalStateException("Authenticated token does not contain an email");
        }
        return email;
    }

    /** Reads the canonical subject, with a compatibility fallback for current Auth Service tokens. */
    public static UUID userId(Jwt jwt) {
        if (jwt == null) {
            throw new IllegalStateException("No authenticated JWT is available");
        }

        String subject = jwt.getSubject();
        // Auth Service currently emits the same identifier as `userId`; prefer `sub` once present.
        if (subject == null || subject.isBlank()) {
            subject = jwt.getClaimAsString("userId");
        }
        if (subject == null || subject.isBlank()) {
            throw new IllegalStateException("Authenticated token does not contain a user subject");
        }

        try {
            return UUID.fromString(subject);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Authenticated token contains an invalid user subject", exception);
        }
    }

    private static Jwt currentJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("No authenticated user is available");
        }

        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            return jwtAuthentication.getToken();
        }
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt;
        }
        throw new IllegalStateException("Authenticated principal is not a JWT");
    }
}
