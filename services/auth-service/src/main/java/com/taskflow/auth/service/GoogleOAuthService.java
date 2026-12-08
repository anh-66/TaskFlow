package com.taskflow.auth.service;

import com.taskflow.auth.dto.AuthResponse;
import com.taskflow.auth.entity.GoogleLoginCode;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.exception.AccessDeniedException;
import com.taskflow.auth.exception.AuthenticationException;
import com.taskflow.auth.repository.GoogleLoginCodeRepository;
import com.taskflow.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class GoogleOAuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final GoogleLoginCodeRepository codeRepository;
    private final AuthService authService;
    private final Clock clock;

    public GoogleOAuthService(
            UserRepository userRepository,
            GoogleLoginCodeRepository codeRepository,
            AuthService authService,
            Clock clock) {
        this.userRepository = userRepository;
        this.codeRepository = codeRepository;
        this.authService = authService;
        this.clock = clock;
    }

    @Transactional
    public String createLoginCode(String subject, String email, String fullName, boolean emailVerified) {
        codeRepository.deleteConsumedOrExpired(nowUtc());
        if (!emailVerified || subject == null || subject.isBlank() || email == null || email.isBlank()) {
            throw new AuthenticationException("Google did not provide a verified email address");
        }

        String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        if (!normalizedEmail.contains("@")) {
            throw new AuthenticationException("Google did not provide a valid email address");
        }

        User user = userRepository.findByGoogleSubject(subject).orElseGet(() ->
                userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null));

        if (user == null) {
            user = new User();
            user.setId(UUID.randomUUID());
            user.setEmail(normalizedEmail);
            user.setFullName(fullName == null || fullName.isBlank()
                    ? normalizedEmail.substring(0, normalizedEmail.indexOf('@'))
                    : fullName.trim());
            user.setActive(true);
        } else if (user.getGoogleSubject() != null && !user.getGoogleSubject().equals(subject)) {
            throw new AuthenticationException("This email is already linked to another Google account");
        }

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AccessDeniedException("User account is locked");
        }
        if (!user.isActive()) {
            throw new AuthenticationException("User account is inactive");
        }

        user.setGoogleSubject(subject);
        user.setLastLoginAt(nowUtc());
        user = userRepository.saveAndFlush(user);

        byte[] randomCode = new byte[32];
        SECURE_RANDOM.nextBytes(randomCode);
        String rawCode = Base64.getUrlEncoder().withoutPadding().encodeToString(randomCode);

        GoogleLoginCode loginCode = new GoogleLoginCode();
        loginCode.setId(UUID.randomUUID());
        loginCode.setUser(user);
        loginCode.setCodeHash(hashCode(rawCode));
        loginCode.setExpiresAt(nowUtc().plusMinutes(2));
        codeRepository.save(loginCode);
        return rawCode;
    }

    @Transactional
    public AuthResponse exchangeLoginCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new AuthenticationException("Google login code is invalid or expired");
        }

        GoogleLoginCode loginCode = codeRepository.findByCodeHashForUpdate(hashCode(rawCode))
                .orElseThrow(() -> new AuthenticationException("Google login code is invalid or expired"));
        LocalDateTime now = nowUtc();
        if (loginCode.getConsumedAt() != null || !loginCode.getExpiresAt().isAfter(now)) {
            throw new AuthenticationException("Google login code is invalid or expired");
        }

        loginCode.setConsumedAt(now);
        codeRepository.save(loginCode);
        return authService.createSessionForOAuthUser(loginCode.getUser().getId());
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    private static String hashCode(String rawCode) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(rawCode.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }
}
