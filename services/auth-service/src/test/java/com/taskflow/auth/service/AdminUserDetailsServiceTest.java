package com.taskflow.auth.service;

import com.taskflow.auth.entity.User;
import com.taskflow.auth.exception.ResourceNotFoundException;
import com.taskflow.auth.repository.RefreshTokenRepository;
import com.taskflow.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserDetailsServiceTest {
    @Test
    void returnsAccountFieldsAndOnlyActiveRefreshTokenCount() {
        UserRepository users = mock(UserRepository.class);
        RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        UUID id = UUID.randomUUID();
        User user = new User();
        user.setId(id);
        user.setEmail("member@example.com");
        user.setFullName("Member");
        user.setActive(true);
        when(users.findById(id)).thenReturn(Optional.of(user));
        when(tokens.countActiveByUserId(id, java.time.LocalDateTime.of(2026, 1, 1, 0, 0))).thenReturn(2L);

        var response = new AdminUserDetailsService(users, tokens, clock).get(id);

        assertEquals(id, response.id());
        assertEquals(2, response.activeRefreshTokenCount());
        assertEquals("Member", response.displayName());
        verify(tokens).countActiveByUserId(id, java.time.LocalDateTime.of(2026, 1, 1, 0, 0));
    }

    @Test
    void returnsNotFoundForUnknownUser() {
        UserRepository users = mock(UserRepository.class);
        when(users.findById(org.mockito.ArgumentMatchers.any())).thenReturn(Optional.empty());
        AdminUserDetailsService service = new AdminUserDetailsService(users,
                mock(RefreshTokenRepository.class), Clock.systemUTC());

        assertThrows(ResourceNotFoundException.class, () -> service.get(UUID.randomUUID()));
    }
}
