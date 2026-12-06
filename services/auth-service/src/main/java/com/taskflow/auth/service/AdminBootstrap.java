package com.taskflow.auth.service;

import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger logger = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String displayName;

    public AdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @org.springframework.beans.factory.annotation.Value("${ADMIN_EMAIL:}") String email,
            @org.springframework.beans.factory.annotation.Value("${ADMIN_PASSWORD:}") String password,
            @org.springframework.beans.factory.annotation.Value("${ADMIN_DISPLAY_NAME:}") String displayName) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.password = password;
        this.displayName = displayName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByPlatformRole(PlatformRole.SYSTEM_ADMIN)) {
            return;
        }
        String normalizedEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        if (!email.isBlank() && userRepository.findByEmailIgnoreCase(normalizedEmail).isPresent()) {
            logger.warn("Admin bootstrap skipped because ADMIN_EMAIL belongs to an existing account; no role was changed.");
            return;
        }
        if (email.isBlank() || password.isBlank() || displayName.isBlank()) {
            logger.warn("No platform administrator exists; configure ADMIN_EMAIL, ADMIN_PASSWORD, and ADMIN_DISPLAY_NAME to bootstrap one.");
            return;
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        User admin = new User();
        admin.setId(UUID.randomUUID());
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setFullName(displayName.trim());
        admin.setActive(true);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setPlatformRole(PlatformRole.SYSTEM_ADMIN);
        admin.setCreatedAt(now);
        admin.setUpdatedAt(now);
        userRepository.save(admin);
        logger.info("Bootstrapped the first platform administrator.");
    }
}
