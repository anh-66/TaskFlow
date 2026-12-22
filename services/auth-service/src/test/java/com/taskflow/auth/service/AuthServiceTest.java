package com.taskflow.auth.service;

import com.taskflow.auth.dto.ChangePasswordRequest;
import com.taskflow.auth.dto.LoginRequest;
import com.taskflow.auth.dto.RegisterRequest;
import com.taskflow.auth.dto.ResetPasswordRequest;
import com.taskflow.auth.service.JwtTokenService.IssuedAccessToken;
import com.taskflow.auth.entity.OtpPurpose;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.exception.AuthenticationException;
import com.taskflow.auth.exception.AccessDeniedException;
import com.taskflow.auth.exception.ResourceConflictException;
import com.taskflow.auth.repository.RefreshTokenRepository;
import com.taskflow.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.mock.web.MockMultipartFile;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    private UserRepository userRepository;
    private RefreshTokenRepository refreshTokenRepository;
    private PasswordEncoder passwordEncoder;
    private JwtTokenService jwtTokenService;
    private EmailOtpService emailOtpService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtTokenService = mock(JwtTokenService.class);
        emailOtpService = mock(EmailOtpService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        authService = new AuthService(userRepository, refreshTokenRepository, passwordEncoder,
                jwtTokenService, emailOtpService, clock, Duration.ofDays(30));
    }

    @Test
    void registerRejectsAnEmailThatAlreadyExists() {
        when(userRepository.existsByEmailIgnoreCase("member@example.com")).thenReturn(true);

        ResourceConflictException exception = assertThrows(ResourceConflictException.class,
                () -> authService.register(new RegisterRequest(" Member@Example.com ", "password123", "Member", "123456")));

        assertEquals("An account with this email already exists", exception.getMessage());
        verify(userRepository, never()).saveAndFlush(any(User.class));
        verify(emailOtpService, never()).verifyAndConsume(any(), any(), any());
    }

    @Test
    void registerVerifiesOtpBeforeCreatingAccount() {
        when(userRepository.existsByEmailIgnoreCase("member@example.com")).thenReturn(false);
        when(passwordEncoder.encode("password123")).thenReturn("encoded-password");
        when(jwtTokenService.issue(any(User.class))).thenReturn(new IssuedAccessToken("access-token", 900));

        authService.register(new RegisterRequest("member@example.com", "password123", "Member", "654321"));

        verify(emailOtpService).verifyAndConsume("member@example.com", OtpPurpose.REGISTER, "654321");
        verify(userRepository).saveAndFlush(any(User.class));
    }

    @Test
    void loginRejectsAnIncorrectPassword() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("member@example.com");
        user.setPasswordHash("bcrypt-hash");
        user.setActive(true);
        when(userRepository.findByEmailIgnoreCase("member@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "bcrypt-hash")).thenReturn(false);

        AuthenticationException exception = assertThrows(AuthenticationException.class,
                () -> authService.login(new LoginRequest("member@example.com", "wrong-password")));

        assertEquals("Email or password is incorrect", exception.getMessage());
        verify(jwtTokenService, never()).issue(any(User.class));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void successfulLoginRecordsLastLoginTime() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("member@example.com");
        user.setPasswordHash("bcrypt-hash");
        user.setActive(true);
        when(userRepository.findByEmailIgnoreCase("member@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-password", "bcrypt-hash")).thenReturn(true);
        when(jwtTokenService.issue(user)).thenReturn(new IssuedAccessToken("access-token", 900));

        authService.login(new LoginRequest("member@example.com", "correct-password"));

        assertEquals(java.time.LocalDateTime.of(2026, 1, 1, 0, 0), user.getLastLoginAt());
        verify(userRepository).save(user);
    }

    @Test
    void lockedUserCannotLogIn() {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail("member@example.com");
        user.setPasswordHash("bcrypt-hash");
        user.setStatus(com.taskflow.auth.entity.UserStatus.LOCKED);
        user.setActive(false);
        when(userRepository.findByEmailIgnoreCase("member@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("correct-password", "bcrypt-hash")).thenReturn(true);

        assertThrows(AccessDeniedException.class,
                () -> authService.login(new LoginRequest("member@example.com", "correct-password")));
        verify(jwtTokenService, never()).issue(any(User.class));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void updateAvatarStoresImageAndReturnsDataUrl() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("member@example.com");
        user.setFullName("Member");
        user.setActive(true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MockMultipartFile avatar = new MockMultipartFile(
                "avatar", "avatar.png", "image/png", new byte[] { 1, 2, 3 });

        var response = authService.updateAvatar(userId, avatar);

        assertEquals("image/png", user.getAvatarContentType());
        assertEquals("data:image/png;base64,AQID", response.avatarUrl());
    }

    @Test
    void changePasswordUpdatesHashWhenCurrentPasswordMatches() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("member@example.com");
        user.setPasswordHash("old-hash");
        user.setActive(true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old-pass-123", "old-hash")).thenReturn(true);
        when(passwordEncoder.matches("new-pass-123", "old-hash")).thenReturn(false);
        when(passwordEncoder.encode("new-pass-123")).thenReturn("new-hash");

        authService.changePassword(userId, new ChangePasswordRequest("old-pass-123", "new-pass-123", "123456"));

        verify(emailOtpService).verifyAndConsume("member@example.com", OtpPurpose.CHANGE_PASSWORD, "123456");
        assertEquals("new-hash", user.getPasswordHash());
        verify(userRepository).save(user);
    }

    @Test
    void changePasswordRejectsIncorrectCurrentPassword() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setPasswordHash("old-hash");
        user.setActive(true);

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-pass", "old-hash")).thenReturn(false);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> authService.changePassword(userId, new ChangePasswordRequest("wrong-pass", "new-pass-123", "123456")));

        assertEquals("Mật khẩu hiện tại không đúng", exception.getMessage());
        verify(emailOtpService, never()).verifyAndConsume(any(), any(), any());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void resetPasswordVerifiesOtpUpdatesPasswordAndRevokesTokens() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("member@example.com");
        user.setPasswordHash("old-hash");
        user.setActive(true);

        when(userRepository.findByEmailIgnoreCase("member@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("new-pass-123")).thenReturn("new-hash");

        authService.resetPassword(new ResetPasswordRequest("Member@Example.com", "654321", "new-pass-123"));

        verify(emailOtpService).verifyAndConsume("member@example.com", OtpPurpose.RESET_PASSWORD, "654321");
        assertEquals("new-hash", user.getPasswordHash());
        verify(userRepository).save(user);
        verify(refreshTokenRepository).revokeAllActiveByUserId(userId, java.time.LocalDateTime.of(2026, 1, 1, 0, 0));
    }

    @Test
    void sendResetPasswordOtpRejectsUnknownEmail() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertThrows(com.taskflow.auth.exception.ResourceNotFoundException.class,
                () -> authService.sendResetPasswordOtp("missing@example.com"));
        verify(emailOtpService, never()).sendOtp(any(), any());
    }
}
