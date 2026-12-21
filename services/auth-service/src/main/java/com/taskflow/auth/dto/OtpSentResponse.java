package com.taskflow.auth.dto;

public record OtpSentResponse(
        String message,
        long expiresInSeconds,
        long resendAfterSeconds
) {
}
