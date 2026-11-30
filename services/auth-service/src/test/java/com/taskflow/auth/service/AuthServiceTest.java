package com.taskflow.auth.service;

import com.taskflow.auth.dto.LoginRequest;
import com.taskflow.auth.dto.RegisterRequest;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.exception.AuthenticationException;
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
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtTokenService = mock(JwtTokenService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        authService = new AuthService(userRepository, refreshTokenRepository, passwordEncoder,
                jwtTokenService, clock, Duration.ofDays(30));
    }

    @Test
    void registerRejectsAnEmailThatAlreadyExists() {
        when(userRepository.existsByEmailIgnoreCase("member@example.com")).thenReturn(true);

        ResourceConflictException exception = assertThrows(ResourceConflictException.class,
                () -> authService.register(new RegisterRequest(" Member@Example.com ", "password123", "Member")));

        assertEquals("An account with this email already exists", exception.getMessage());
        verify(userRepository, never()).saveAndFlush(any(User.class));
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
}
