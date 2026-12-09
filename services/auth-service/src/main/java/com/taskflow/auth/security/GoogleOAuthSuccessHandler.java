package com.taskflow.auth.security;

import com.taskflow.auth.service.GoogleOAuthService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Map;

@Component
public class GoogleOAuthSuccessHandler implements AuthenticationSuccessHandler {
    private final GoogleOAuthService googleOAuthService;
    private final String frontendUrl;

    public GoogleOAuthSuccessHandler(
            GoogleOAuthService googleOAuthService,
            @Value("${taskflow.frontend-url}") String frontendUrl) {
        this.googleOAuthService = googleOAuthService;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication) throws IOException, ServletException {
        try {
            if (!(authentication.getPrincipal() instanceof OidcUser oidcUser)) {
                throw new IllegalStateException("Google did not return an OpenID Connect user");
            }
            Map<String, Object> claims = oidcUser.getAttributes();
            Object verifiedClaim = claims.get("email_verified");
            boolean emailVerified = Boolean.TRUE.equals(verifiedClaim)
                    || "true".equalsIgnoreCase(String.valueOf(verifiedClaim));
            String code = googleOAuthService.createLoginCode(
                    String.valueOf(claims.get("sub")),
                    claims.get("email") instanceof String email ? email : null,
                    claims.get("name") instanceof String name ? name : null,
                    emailVerified);
            invalidateOAuthSession(request);
            response.sendRedirect(frontendUrl + "/oauth/callback#code=" + code);
        } catch (RuntimeException exception) {
            invalidateOAuthSession(request);
            response.sendRedirect(frontendUrl + "/oauth/callback#error=google_login_failed");
        }
    }

    private static void invalidateOAuthSession(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
