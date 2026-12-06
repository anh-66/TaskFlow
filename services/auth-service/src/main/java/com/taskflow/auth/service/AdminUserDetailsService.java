package com.taskflow.auth.service;

import com.taskflow.auth.dto.AdminUserDetailsResponse;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.exception.ResourceNotFoundException;
import com.taskflow.auth.repository.RefreshTokenRepository;
import com.taskflow.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Service
public class AdminUserDetailsService {
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;

    public AdminUserDetailsService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public AdminUserDetailsResponse get(UUID id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User account was not found"));
        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        long activeTokens = refreshTokenRepository.countActiveByUserId(id, now);
        return AdminUserDetailsResponse.from(user, activeTokens);
    }
}
