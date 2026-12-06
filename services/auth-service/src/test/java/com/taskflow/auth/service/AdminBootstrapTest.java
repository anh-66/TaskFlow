package com.taskflow.auth.service;

import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminBootstrapTest {
    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        when(userRepository.existsByPlatformRole(PlatformRole.SYSTEM_ADMIN)).thenReturn(false);
    }

    @Test
    void createsFirstAdminWhenAllValuesAreConfigured() {
        when(userRepository.findByEmailIgnoreCase("admin@example.invalid")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("bootstrap-password")).thenReturn("bcrypt-hash");
        AdminBootstrap bootstrap = bootstrap("admin@example.invalid", "bootstrap-password", "Example Admin");

        bootstrap.run(new DefaultApplicationArguments(new String[0]));

        org.mockito.ArgumentCaptor<User> userCaptor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User created = userCaptor.getValue();
        assertEquals(PlatformRole.SYSTEM_ADMIN, created.getPlatformRole());
        assertEquals("bcrypt-hash", created.getPasswordHash());
        assertEquals("ACTIVE", created.getStatus().name());
    }

    @Test
    void doesNotCreateAnotherAdminWhenOneAlreadyExists() {
        when(userRepository.existsByPlatformRole(PlatformRole.SYSTEM_ADMIN)).thenReturn(true);

        bootstrap("admin@example.invalid", "bootstrap-password", "Example Admin")
                .run(new DefaultApplicationArguments(new String[0]));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void doesNotPromoteAnExistingRegularAccount() {
        when(userRepository.findByEmailIgnoreCase("member@example.invalid"))
                .thenReturn(Optional.of(new User()));

        bootstrap("member@example.invalid", "bootstrap-password", "Member")
                .run(new DefaultApplicationArguments(new String[0]));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void missingValuesDoNotFailOrCreateAnAdmin() {
        bootstrap("", "", "").run(new DefaultApplicationArguments(new String[0]));

        verify(userRepository, never()).save(any(User.class));
    }

    private AdminBootstrap bootstrap(String email, String password, String displayName) {
        return new AdminBootstrap(userRepository, passwordEncoder, email, password, displayName);
    }
}
