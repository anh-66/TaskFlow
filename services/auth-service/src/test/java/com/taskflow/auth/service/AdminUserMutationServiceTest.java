package com.taskflow.auth.service;

import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.exception.UnprocessableEntityException;
import com.taskflow.auth.repository.RefreshTokenRepository;
import com.taskflow.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserMutationServiceTest {
    private UserRepository users;
    private RefreshTokenRepository tokens;
    private AdminAuditService audits;
    private AdminUserMutationService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        tokens = mock(RefreshTokenRepository.class);
        audits = mock(AdminAuditService.class);
        service = new AdminUserMutationService(users, tokens, audits,
                Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void locksUserRevokesActiveRefreshTokensAndAuditsReason() {
        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User user = user(targetId, PlatformRole.USER, UserStatus.ACTIVE);
        when(users.findById(targetId)).thenReturn(Optional.of(user));

        var response = service.lock(adminId, targetId, "policy violation");

        assertEquals(UserStatus.LOCKED, user.getStatus());
        assertEquals("policy violation", user.getLockedReason());
        assertEquals("LOCKED", response.status());
        verify(tokens).revokeAllActiveByUserId(targetId,
                java.time.LocalDateTime.of(2026, 1, 1, 0, 0));
        verify(audits).record(adminId, "USER_LOCKED", "USER", targetId, "policy violation");
    }

    @Test
    void repeatedLockDoesNotWriteAnotherAudit() {
        UUID targetId = UUID.randomUUID();
        when(users.findById(targetId)).thenReturn(Optional.of(user(targetId, PlatformRole.USER, UserStatus.LOCKED)));

        service.lock(UUID.randomUUID(), targetId, "ignored reason");

        verify(audits, never()).record(any(), any(), any(), any(), any());
        verify(tokens, never()).revokeAllActiveByUserId(any(), any());
    }

    @Test
    void rejectsSelfLockAndSystemAdminLock() {
        UUID adminId = UUID.randomUUID();
        assertThrows(UnprocessableEntityException.class, () -> service.lock(adminId, adminId, "reason"));

        UUID targetId = UUID.randomUUID();
        when(users.findById(targetId))
                .thenReturn(Optional.of(user(targetId, PlatformRole.SYSTEM_ADMIN, UserStatus.ACTIVE)));
        assertThrows(UnprocessableEntityException.class, () -> service.lock(adminId, targetId, "reason"));
    }

    @Test
    void unlocksAndRecordsAudit() {
        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        User user = user(targetId, PlatformRole.USER, UserStatus.LOCKED);
        user.setLockedAt(java.time.LocalDateTime.now());
        user.setLockedReason("old reason");
        when(users.findById(targetId)).thenReturn(Optional.of(user));

        service.unlock(adminId, targetId);

        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertEquals(null, user.getLockedAt());
        assertEquals(null, user.getLockedReason());
        verify(audits).record(adminId, "USER_UNLOCKED", "USER", targetId, null);
    }

    private User user(UUID id, PlatformRole role, UserStatus status) {
        User user = new User();
        user.setId(id);
        user.setPlatformRole(role);
        user.setStatus(status);
        user.setActive(status == UserStatus.ACTIVE);
        return user;
    }
}
