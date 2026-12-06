package com.taskflow.auth.service;

import com.taskflow.auth.dto.AdminUserActionResponse;
import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.exception.ResourceNotFoundException;
import com.taskflow.auth.exception.UnprocessableEntityException;
import com.taskflow.auth.repository.RefreshTokenRepository;
import com.taskflow.auth.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

@Service
public class AdminUserMutationService {
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AdminAuditService auditService;
    private final Clock clock;

    public AdminUserMutationService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            AdminAuditService auditService,
            Clock clock) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public AdminUserActionResponse lock(UUID adminId, UUID targetId, String reason) {
        if (adminId.equals(targetId)) {
            throw new UnprocessableEntityException("Administrators cannot lock their own account");
        }
        User user = requireUser(targetId);
        if (user.getPlatformRole() == PlatformRole.SYSTEM_ADMIN) {
            throw new UnprocessableEntityException("Platform administrator accounts cannot be locked");
        }
        if (user.getStatus() == UserStatus.LOCKED) {
            return new AdminUserActionResponse(targetId, UserStatus.LOCKED.name());
        }

        LocalDateTime now = nowUtc();
        user.setStatus(UserStatus.LOCKED);
        user.setActive(false);
        user.setLockedAt(now);
        user.setLockedReason(reason.trim());
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(targetId, now);
        auditService.record(adminId, "USER_LOCKED", "USER", targetId, reason.trim());
        return new AdminUserActionResponse(targetId, UserStatus.LOCKED.name());
    }

    @Transactional
    public AdminUserActionResponse unlock(UUID adminId, UUID targetId) {
        User user = requireUser(targetId);
        user.setStatus(UserStatus.ACTIVE);
        user.setActive(true);
        user.setLockedAt(null);
        user.setLockedReason(null);
        userRepository.save(user);
        auditService.record(adminId, "USER_UNLOCKED", "USER", targetId, null);
        return new AdminUserActionResponse(targetId, UserStatus.ACTIVE.name());
    }

    private User requireUser(UUID targetId) {
        return userRepository.findById(targetId)
                .orElseThrow(() -> new ResourceNotFoundException("User account was not found"));
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
