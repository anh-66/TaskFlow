package com.taskflow.auth.service;

import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.exception.AccessDeniedException;
import com.taskflow.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminAccessServiceTest {
    private UserRepository userRepository;
    private AdminAccessService adminAccessService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        adminAccessService = new AdminAccessService(userRepository);
    }

    @Test
    void permitsAnActiveSystemAdmin() {
        UUID userId = UUID.randomUUID();
        User admin = user(PlatformRole.SYSTEM_ADMIN, UserStatus.ACTIVE, true);
        when(userRepository.findById(userId)).thenReturn(Optional.of(admin));

        assertSame(admin, adminAccessService.requireAdmin(userId));
    }

    @Test
    void rejectsRegularUsersAndLockedAdmins() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user(PlatformRole.USER, UserStatus.ACTIVE, true)));
        assertThrows(AccessDeniedException.class, () -> adminAccessService.requireAdmin(userId));

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user(PlatformRole.SYSTEM_ADMIN, UserStatus.LOCKED, false)));
        assertThrows(AccessDeniedException.class, () -> adminAccessService.requireAdmin(userId));
    }

    private User user(PlatformRole role, UserStatus status, boolean active) {
        User user = new User();
        user.setPlatformRole(role);
        user.setStatus(status);
        user.setActive(active);
        return user;
    }
}
