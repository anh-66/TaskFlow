package com.taskflow.auth.service;

import com.taskflow.auth.dto.OtpSentResponse;
import com.taskflow.auth.entity.EmailOtpCode;
import com.taskflow.auth.entity.OtpPurpose;
import com.taskflow.auth.repository.EmailOtpCodeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

@Service
public class EmailOtpService {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int OTP_LENGTH = 6;

    private final EmailOtpCodeRepository otpRepository;
    private final EmailSenderService emailSenderService;
    private final Clock clock;
    private final Duration otpTtl;
    private final Duration resendCooldown;
    private final int maxAttempts;

    public EmailOtpService(
            EmailOtpCodeRepository otpRepository,
            EmailSenderService emailSenderService,
            Clock clock,
            @Value("${taskflow.otp.ttl:5m}") Duration otpTtl,
            @Value("${taskflow.otp.resend-cooldown:60s}") Duration resendCooldown,
            @Value("${taskflow.otp.max-attempts:5}") int maxAttempts) {
        if (otpTtl.isNegative() || otpTtl.isZero()) {
            throw new IllegalArgumentException("OTP TTL must be positive");
        }
        if (resendCooldown.isNegative()) {
            throw new IllegalArgumentException("OTP resend cooldown must not be negative");
        }
        if (maxAttempts <= 0) {
            throw new IllegalArgumentException("OTP max attempts must be positive");
        }
        this.otpRepository = otpRepository;
        this.emailSenderService = emailSenderService;
        this.clock = clock;
        this.otpTtl = otpTtl;
        this.resendCooldown = resendCooldown;
        this.maxAttempts = maxAttempts;
    }

    @Transactional
    public OtpSentResponse sendOtp(String rawEmail, OtpPurpose purpose) {
        String email = normalizeEmail(rawEmail);
        LocalDateTime now = nowUtc();

        otpRepository.findFirstByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(email, purpose)
                .ifPresent(latest -> {
                    LocalDateTime allowedAt = latest.getCreatedAt().plus(resendCooldown);
                    if (latest.getConsumedAt() == null && now.isBefore(allowedAt)) {
                        long waitSeconds = Math.max(1, Duration.between(now, allowedAt).toSeconds());
                        throw new IllegalArgumentException(
                                "Vui lòng đợi " + waitSeconds + " giây trước khi yêu cầu gửi lại mã OTP");
                    }
                });

        otpRepository.consumeAllActive(email, purpose, now);
        otpRepository.deleteConsumedOrExpired(now.minusDays(1));

        String rawCode = generateCode();
        EmailOtpCode otp = new EmailOtpCode();
        otp.setId(UUID.randomUUID());
        otp.setEmail(email);
        otp.setPurpose(purpose);
        otp.setCodeHash(hashCode(email, purpose, rawCode));
        otp.setAttempts(0);
        otp.setMaxAttempts(maxAttempts);
        otp.setCreatedAt(now);
        otp.setExpiresAt(now.plus(otpTtl));
        otpRepository.save(otp);

        emailSenderService.sendOtpEmail(email, rawCode, purpose, otpTtl);

        return new OtpSentResponse(
                "Mã OTP đã được gửi đến email của bạn",
                otpTtl.toSeconds(),
                resendCooldown.toSeconds());
    }

    @Transactional
    public void verifyAndConsume(String rawEmail, OtpPurpose purpose, String rawCode) {
        if (rawCode == null || !rawCode.trim().matches("\\d{6}")) {
            throw new IllegalArgumentException("Mã OTP phải gồm đúng 6 chữ số");
        }
        String email = normalizeEmail(rawEmail);
        String code = rawCode.trim();
        LocalDateTime now = nowUtc();

        EmailOtpCode otp = otpRepository.findLatestActiveForUpdate(email, purpose)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Không tìm thấy mã OTP hợp lệ. Vui lòng yêu cầu gửi mã OTP mới"));

        if (!otp.getExpiresAt().isAfter(now)) {
            otp.setConsumedAt(now);
            otpRepository.save(otp);
            throw new IllegalArgumentException("Mã OTP đã hết hạn. Vui lòng yêu cầu gửi mã mới");
        }

        if (otp.getAttempts() >= otp.getMaxAttempts()) {
            otp.setConsumedAt(now);
            otpRepository.save(otp);
            throw new IllegalArgumentException("Bạn đã nhập sai mã OTP quá số lần cho phép. Vui lòng yêu cầu mã mới");
        }

        String expectedHash = otp.getCodeHash();
        String actualHash = hashCode(email, purpose, code);
        if (!MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                actualHash.getBytes(StandardCharsets.UTF_8))) {
            int nextAttempts = otp.getAttempts() + 1;
            otp.setAttempts(nextAttempts);
            if (nextAttempts >= otp.getMaxAttempts()) {
                otp.setConsumedAt(now);
                otpRepository.save(otp);
                throw new IllegalArgumentException(
                        "Bạn đã nhập sai mã OTP quá số lần cho phép. Vui lòng yêu cầu mã mới");
            }
            otpRepository.save(otp);
            int remaining = otp.getMaxAttempts() - nextAttempts;
            throw new IllegalArgumentException(
                    "Mã OTP không đúng. Bạn còn " + remaining + " lần thử");
        }

        otp.setConsumedAt(now);
        otpRepository.save(otp);
    }

    static String hashCode(String email, OtpPurpose purpose, String code) {
        String payload = purpose.name() + ":" + normalizeEmail(email) + ":" + code;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private String generateCode() {
        int bound = (int) Math.pow(10, OTP_LENGTH);
        int value = SECURE_RANDOM.nextInt(bound);
        return String.format("%0" + OTP_LENGTH + "d", value);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
