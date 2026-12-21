package com.taskflow.auth.service;

import com.taskflow.auth.entity.EmailOtpCode;
import com.taskflow.auth.entity.OtpPurpose;
import com.taskflow.auth.repository.EmailOtpCodeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailOtpServiceTest {
    private EmailOtpCodeRepository otpRepository;
    private EmailSenderService emailSenderService;
    private Clock clock;
    private EmailOtpService emailOtpService;

    @BeforeEach
    void setUp() {
        otpRepository = mock(EmailOtpCodeRepository.class);
        emailSenderService = mock(EmailSenderService.class);
        clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        emailOtpService = new EmailOtpService(
                otpRepository, emailSenderService, clock,
                Duration.ofMinutes(5), Duration.ofSeconds(60), 5);
    }

    @Test
    void sendOtpEnforcesCooldownForActiveRecentCode() {
        EmailOtpCode recent = new EmailOtpCode();
        recent.setCreatedAt(LocalDateTime.of(2025, 12, 31, 23, 59, 30));
        recent.setConsumedAt(null);
        when(otpRepository.findFirstByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(
                "user@example.com", OtpPurpose.REGISTER))
                .thenReturn(Optional.of(recent));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> emailOtpService.sendOtp("USER@example.com", OtpPurpose.REGISTER));

        assertEquals("Vui lòng đợi 30 giây trước khi yêu cầu gửi lại mã OTP", ex.getMessage());
    }

    @Test
    void verifyAndConsumeAcceptsValidCodeAndMarksConsumed() {
        EmailOtpCode otp = new EmailOtpCode();
        otp.setId(UUID.randomUUID());
        otp.setEmail("user@example.com");
        otp.setPurpose(OtpPurpose.CHANGE_PASSWORD);
        otp.setCodeHash(EmailOtpService.hashCode("user@example.com", OtpPurpose.CHANGE_PASSWORD, "123456"));
        otp.setAttempts(0);
        otp.setMaxAttempts(5);
        otp.setCreatedAt(LocalDateTime.of(2025, 12, 31, 23, 59, 0));
        otp.setExpiresAt(LocalDateTime.of(2026, 1, 1, 0, 4, 0));

        when(otpRepository.findLatestActiveForUpdate("user@example.com", OtpPurpose.CHANGE_PASSWORD))
                .thenReturn(Optional.of(otp));

        emailOtpService.verifyAndConsume("user@example.com", OtpPurpose.CHANGE_PASSWORD, "123456");

        assertNotNull(otp.getConsumedAt());
        verify(otpRepository).save(otp);
    }

    @Test
    void verifyAndConsumeIncrementsAttemptsOnWrongCode() {
        EmailOtpCode otp = new EmailOtpCode();
        otp.setId(UUID.randomUUID());
        otp.setEmail("user@example.com");
        otp.setPurpose(OtpPurpose.REGISTER);
        otp.setCodeHash(EmailOtpService.hashCode("user@example.com", OtpPurpose.REGISTER, "123456"));
        otp.setAttempts(0);
        otp.setMaxAttempts(5);
        otp.setExpiresAt(LocalDateTime.of(2026, 1, 1, 0, 5, 0));

        when(otpRepository.findLatestActiveForUpdate("user@example.com", OtpPurpose.REGISTER))
                .thenReturn(Optional.of(otp));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> emailOtpService.verifyAndConsume("user@example.com", OtpPurpose.REGISTER, "999999"));

        assertEquals("Mã OTP không đúng. Bạn còn 4 lần thử", ex.getMessage());
        assertEquals(1, otp.getAttempts());
        verify(otpRepository).save(otp);
    }

    @Test
    void sendOtpSavesAndDispatchesEmail() {
        when(otpRepository.findFirstByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(
                "user@example.com", OtpPurpose.REGISTER))
                .thenReturn(Optional.empty());

        var res = emailOtpService.sendOtp("user@example.com", OtpPurpose.REGISTER);

        assertEquals(300, res.expiresInSeconds());
        assertEquals(60, res.resendAfterSeconds());
        verify(otpRepository).consumeAllActive(eq("user@example.com"), eq(OtpPurpose.REGISTER), any());
        verify(otpRepository).save(any(EmailOtpCode.class));
        verify(emailSenderService).sendOtpEmail(
                eq("user@example.com"), any(String.class), eq(OtpPurpose.REGISTER), eq(Duration.ofMinutes(5)));
    }
}
