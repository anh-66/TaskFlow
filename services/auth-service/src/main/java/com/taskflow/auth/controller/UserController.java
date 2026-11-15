package com.taskflow.auth.controller;

import com.taskflow.auth.dto.UpdateProfileRequest;
import com.taskflow.auth.dto.UserResponse;
import com.taskflow.auth.exception.AuthenticationException;
import com.taskflow.auth.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {
    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    public UserResponse getCurrentUser(@AuthenticationPrincipal Jwt jwt) {
        return authService.getProfile(userIdFrom(jwt));
    }

    @PutMapping("/me")
    public UserResponse updateCurrentUser(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {
        return authService.updateProfile(userIdFrom(jwt), request);
    }

    private UUID userIdFrom(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getClaimAsString("userId"));
        } catch (RuntimeException ex) {
            throw new AuthenticationException("Access token does not contain a valid userId");
        }
    }
}
