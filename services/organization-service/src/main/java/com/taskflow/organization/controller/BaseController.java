package com.taskflow.organization.controller;

import com.taskflow.common.security.CurrentUser;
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
        return CurrentUser.userId();
    }

    protected UUID userIdFrom(Jwt jwt) {
        return CurrentUser.userId(jwt);
    }
}
