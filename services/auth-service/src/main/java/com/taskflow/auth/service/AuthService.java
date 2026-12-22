package com.taskflow.auth.service;

import com.taskflow.auth.dto.AuthResponse;
import com.taskflow.auth.dto.ChangePasswordRequest;
import com.taskflow.auth.dto.LoginRequest;
import com.taskflow.auth.dto.RegisterRequest;
import com.taskflow.auth.dto.LookupUserResponse;
import com.taskflow.auth.dto.OtpSentResponse;
import com.taskflow.auth.dto.ResetPasswordRequest;
import com.taskflow.auth.dto.UpdateProfileRequest;
import com.taskflow.auth.dto.UserResponse;
import com.taskflow.auth.entity.OtpPurpose;
import com.taskflow.auth.entity.RefreshToken;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.exception.AccessDeniedException;
import com.taskflow.auth.exception.AuthenticationException;
import com.taskflow.auth.exception.ResourceConflictException;
import com.taskflow.auth.exception.ResourceNotFoundException;
import com.taskflow.auth.repository.RefreshTokenRepository;
import com.taskflow.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final EmailOtpService emailOtpService;
    private final Clock clock;
    private final Duration refreshTokenTtl;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            EmailOtpService emailOtpService,
            Clock clock,
            @Value("${jwt.refresh-token-ttl}") Duration refreshTokenTtl) {
        if (refreshTokenTtl.isNegative() || refreshTokenTtl.isZero()) {
            throw new IllegalArgumentException("JWT refresh token TTL must be positive");
        }
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.emailOtpService = emailOtpService;
        this.clock = clock;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @Transactional
    public OtpSentResponse sendRegistrationOtp(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResourceConflictException("An account with this email already exists");
        }
        return emailOtpService.sendOtp(email, OtpPurpose.REGISTER);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        validateBcryptPasswordLength(request.password());
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ResourceConflictException("An account with this email already exists");
        }

        emailOtpService.verifyAndConsume(email, OtpPurpose.REGISTER, request.otp());

        Instant now = clock.instant();
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(normalizeOptionalName(request.fullName()));
        user.setActive(true);
        user.setCreatedAt(LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        user.setUpdatedAt(LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new ResourceConflictException("An account with this email already exists");
        }
        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        validateBcryptPasswordLength(request.password());
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AuthenticationException("Email or password is incorrect"));
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AuthenticationException("Email or password is incorrect");
        }
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AccessDeniedException("User account is locked");
        }
        if (!user.isActive()) {
            throw new AuthenticationException("Email or password is incorrect");
        }
        user.setLastLoginAt(nowUtc());
        userRepository.save(user);
        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        RefreshToken oldToken = refreshTokenRepository.findByTokenHashForUpdate(hashToken(rawRefreshToken))
                .orElseThrow(() -> new AuthenticationException("Refresh token is invalid or expired"));
        LocalDateTime now = nowUtc();
        if (oldToken.getRevokedAt() != null || !oldToken.getExpiresAt().isAfter(now)
                || !oldToken.getUser().isActive()) {
            throw new AuthenticationException("Refresh token is invalid or expired");
        }

        oldToken.setRevokedAt(now);
        refreshTokenRepository.save(oldToken);
        return issueTokenPair(oldToken.getUser());
    }

    @Transactional
    public AuthResponse createSessionForOAuthUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthenticationException("User account was not found"));
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AccessDeniedException("User account is locked");
        }
        if (!user.isActive()) {
            throw new AuthenticationException("User account is inactive");
        }
        user.setLastLoginAt(nowUtc());
        return issueTokenPair(userRepository.save(user));
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenRepository.findByTokenHashForUpdate(hashToken(rawRefreshToken)).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(nowUtc());
                refreshTokenRepository.save(token);
            }
        });
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID userId) {
        return UserResponse.from(requireActiveUser(userId));
    }

    /**
     * Tra cứu hồ sơ tối thiểu của nhiều người dùng theo ID.
     * <p>
     * ID không tồn tại bị bỏ qua (không báo lỗi). Chỉ trả về id và displayName.
     *
     * @param ids danh sách ID người dùng (tối đa 100, đã được validate trước khi gọi)
     * @return danh sách {@link LookupUserResponse} chỉ chứa id và displayName
     */
    @Transactional(readOnly = true)
    public List<LookupUserResponse> lookupUsers(List<UUID> ids) {
        List<User> users = userRepository.findAllById(ids);
        return users.stream()
                .filter(User::isActive)
                .map(user -> new LookupUserResponse(user.getId(), user.getFullName()))
                .toList();
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = requireActiveUser(userId);
        user.setFullName(request.fullName().trim());
        user.setUpdatedAt(nowUtc());
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateAvatar(UUID userId, MultipartFile file) {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn một ảnh avatar");
        }
        if (file.getSize() > 2 * 1024 * 1024) {
            throw new IllegalArgumentException("Ảnh avatar không được vượt quá 2 MB");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.matches("image/(jpeg|png|gif|webp)")) {
            throw new IllegalArgumentException("Chỉ hỗ trợ ảnh JPEG, PNG, GIF hoặc WebP");
        }

        try {
            User user = requireActiveUser(userId);
            user.setAvatar(file.getBytes());
            user.setAvatarContentType(contentType);
            user.setUpdatedAt(nowUtc());
            return UserResponse.from(userRepository.save(user));
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Không thể đọc dữ liệu ảnh avatar", ex);
        }
    }

    @Transactional
    public UserResponse removeAvatar(UUID userId) {
        User user = requireActiveUser(userId);
        user.setAvatar(null);
        user.setAvatarContentType(null);
        user.setUpdatedAt(nowUtc());
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public boolean verifyPassword(UUID userId, String password) {
        validateBcryptPasswordLength(password);
        User user = requireActiveUser(userId);
        return user.getPasswordHash() != null && passwordEncoder.matches(password, user.getPasswordHash());
    }

    @Transactional
    public OtpSentResponse sendResetPasswordOtp(String rawEmail) {
        String email = normalizeEmail(rawEmail);
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản với email này"));
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AccessDeniedException("Tài khoản đã bị khóa");
        }
        if (!user.isActive()) {
            throw new AuthenticationException("Tài khoản đang bị vô hiệu hóa");
        }
        return emailOtpService.sendOtp(user.getEmail(), OtpPurpose.RESET_PASSWORD);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        validateBcryptPasswordLength(request.newPassword());
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản với email này"));
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new AccessDeniedException("Tài khoản đã bị khóa");
        }
        if (!user.isActive()) {
            throw new AuthenticationException("Tài khoản đang bị vô hiệu hóa");
        }

        emailOtpService.verifyAndConsume(user.getEmail(), OtpPurpose.RESET_PASSWORD, request.otp());

        LocalDateTime now = nowUtc();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setUpdatedAt(now);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
    }

    @Transactional
    public OtpSentResponse sendChangePasswordOtp(UUID userId) {
        User user = requireActiveUser(userId);
        return emailOtpService.sendOtp(user.getEmail(), OtpPurpose.CHANGE_PASSWORD);
    }

    @Transactional
    public void changePassword(UUID userId, ChangePasswordRequest request) {
        validateBcryptPasswordLength(request.currentPassword());
        validateBcryptPasswordLength(request.newPassword());

        User user = requireActiveUser(userId);
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại không đúng");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        emailOtpService.verifyAndConsume(user.getEmail(), OtpPurpose.CHANGE_PASSWORD, request.otp());

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setUpdatedAt(nowUtc());
        userRepository.save(user);
    }

    private User requireActiveUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account was not found"));
        if (!user.isActive()) {
            throw new AuthenticationException("User account is inactive");
        }
        return user;
    }

    private AuthResponse issueTokenPair(User user) {
        JwtTokenService.IssuedAccessToken accessToken = jwtTokenService.issue(user);
        String rawRefreshToken = generateRefreshToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setId(UUID.randomUUID());
        refreshToken.setUser(user);
        refreshToken.setTokenHash(hashToken(rawRefreshToken));
        refreshToken.setExpiresAt(LocalDateTime.ofInstant(clock.instant().plus(refreshTokenTtl), ZoneOffset.UTC));
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse(accessToken.value(), rawRefreshToken, "Bearer",
                accessToken.expiresInSeconds(), UserResponse.from(user));
    }

    private String generateRefreshToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private static void validateBcryptPasswordLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Password must not exceed 72 UTF-8 bytes");
        }
    }

    private static String normalizeOptionalName(String name) {
        return name == null || name.isBlank() ? null : name.trim();
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
