package com.taskflow.auth.controller;

import com.taskflow.auth.dto.AuthResponse;
import com.taskflow.auth.dto.GoogleLoginExchangeRequest;
import com.taskflow.auth.dto.LoginRequest;
import com.taskflow.auth.dto.OtpSentResponse;
import com.taskflow.auth.dto.RefreshTokenRequest;
import com.taskflow.auth.dto.RegisterRequest;
import com.taskflow.auth.dto.ResetPasswordRequest;
import com.taskflow.auth.dto.SendOtpRequest;
import com.taskflow.auth.dto.VerifyPasswordRequest;
import com.taskflow.auth.dto.VerifyPasswordResponse;
import com.taskflow.auth.exception.AuthenticationException;
import com.taskflow.auth.service.AuthService;
import com.taskflow.auth.service.GoogleOAuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.net.URI;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;
    private final GoogleOAuthService googleOAuthService;

    public AuthController(AuthService authService, GoogleOAuthService googleOAuthService) {
        this.authService = authService;
        this.googleOAuthService = googleOAuthService;
    }

    @PostMapping("/register/otp")
    public OtpSentResponse sendRegistrationOtp(@Valid @RequestBody SendOtpRequest request) {
        return authService.sendRegistrationOtp(request.email());
    }

    @PostMapping("/forgot-password/otp")
    public OtpSentResponse sendResetPasswordOtp(@Valid @RequestBody SendOtpRequest request) {
        return authService.sendResetPasswordOtp(request.email());
    }

    @PostMapping("/forgot-password/reset")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @org.springframework.web.bind.annotation.GetMapping("/google")
    public ResponseEntity<Void> startGoogleLogin() {
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, URI.create("/oauth2/authorization/google").toString())
                .build();
    }

    @PostMapping("/google/exchange")
    public AuthResponse exchangeGoogleLoginCode(@Valid @RequestBody GoogleLoginExchangeRequest request) {
        return googleOAuthService.exchangeLoginCode(request.code());
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/verify-password")
    public VerifyPasswordResponse verifyPassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody VerifyPasswordRequest request) {
        UUID userId;
        try {
            userId = UUID.fromString(jwt.getClaimAsString("userId"));
        } catch (RuntimeException ex) {
            throw new AuthenticationException("Access token does not contain a valid userId");
        }
        return new VerifyPasswordResponse(authService.verifyPassword(userId, request.password()));
    }
}
