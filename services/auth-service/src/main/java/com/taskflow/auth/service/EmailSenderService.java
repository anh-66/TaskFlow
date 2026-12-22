package com.taskflow.auth.service;

import com.taskflow.auth.entity.OtpPurpose;
import com.taskflow.auth.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class EmailSenderService {
    private static final Logger logger = LoggerFactory.getLogger(EmailSenderService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final String mailHost;
    private final String mailUsername;
    private final String mailPassword;
    private final String mailFrom;
    private final boolean devLogEnabled;

    public EmailSenderService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword,
            @Value("${taskflow.mail.from:}") String mailFrom,
            @Value("${taskflow.otp.dev-log-enabled:false}") boolean devLogEnabled) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailHost = mailHost;
        this.mailUsername = mailUsername;
        this.mailPassword = mailPassword;
        this.mailFrom = mailFrom;
        this.devLogEnabled = devLogEnabled;
    }

    public void sendOtpEmail(String toEmail, String otpCode, OtpPurpose purpose, Duration ttl) {
        if (!isSmtpConfigured()) {
            if (devLogEnabled) {
                logger.warn("[DEV OTP] SMTP chưa được cấu hình. Mã OTP ({}) cho {} là: {}",
                        purpose, toEmail, otpCode);
                return;
            }
            throw new ServiceUnavailableException(
                    "Chưa cấu hình dịch vụ gửi email (MAIL_HOST, MAIL_USERNAME, MAIL_PASSWORD). Vui lòng kiểm tra file .env.");
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            throw new ServiceUnavailableException("Dịch vụ gửi email chưa sẵn sàng");
        }

        long minutes = Math.max(1, ttl.toMinutes());
        String subject = switch (purpose) {
            case REGISTER -> "[TaskFlow] Mã xác thực OTP đăng ký tài khoản";
            case CHANGE_PASSWORD -> "[TaskFlow] Mã xác thực OTP đổi mật khẩu";
            case RESET_PASSWORD -> "[TaskFlow] Mã xác thực OTP đặt lại mật khẩu";
        };
        String actionText = switch (purpose) {
            case REGISTER -> "đăng ký tài khoản TaskFlow";
            case CHANGE_PASSWORD -> "đổi mật khẩu tài khoản TaskFlow";
            case RESET_PASSWORD -> "đặt lại mật khẩu tài khoản TaskFlow";
        };

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(resolveFromAddress());
        message.setTo(toEmail);
        message.setSubject(subject);
        message.setText(
                "Xin chào,\n\n"
                        + "Mã OTP để " + actionText + " của bạn là: " + otpCode + "\n\n"
                        + "Mã này có hiệu lực trong " + minutes + " phút. "
                        + "Vui lòng không chia sẻ mã này cho bất kỳ ai.\n\n"
                        + "Nếu bạn không thực hiện yêu cầu này, hãy bỏ qua email này.\n\n"
                        + "Trân trọng,\nĐội ngũ TaskFlow");

        try {
            mailSender.send(message);
        } catch (MailException ex) {
            logger.error("Failed to send OTP email to {}", toEmail, ex);
            throw new ServiceUnavailableException(
                    "Không thể gửi email OTP lúc này. Vui lòng kiểm tra cấu hình SMTP hoặc thử lại sau.", ex);
        }
    }

    private boolean isSmtpConfigured() {
        return isRealValue(mailHost)
                && isRealValue(mailUsername)
                && isRealValue(mailPassword);
    }

    private static boolean isRealValue(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String normalized = value.trim().toLowerCase(java.util.Locale.ROOT);
        return !normalized.startsWith("your-")
                && !normalized.contains("change-me")
                && !normalized.equals("example@gmail.com");
    }

    private String resolveFromAddress() {
        return isRealValue(mailFrom) ? mailFrom.trim() : mailUsername.trim();
    }
}
