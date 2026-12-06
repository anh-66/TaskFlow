package com.taskflow.auth.service;

import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.exception.AccessDeniedException;
import com.taskflow.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AdminAccessService {
    private final UserRepository userRepository;

    public AdminAccessService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public User requireAdmin(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("Platform administrator access is required"));
        if (!user.isActive() || user.getStatus() != UserStatus.ACTIVE
                || user.getPlatformRole() != PlatformRole.SYSTEM_ADMIN) {
            throw new AccessDeniedException("Platform administrator access is required");
        }
        return user;
    }
}
