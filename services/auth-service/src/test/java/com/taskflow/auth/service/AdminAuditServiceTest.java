package com.taskflow.auth.service;

import com.taskflow.auth.entity.AdminAuditLog;
import com.taskflow.auth.repository.AdminAuditLogRepository;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminAuditServiceTest {
    @Test
    void recordsTheSuppliedAuditDetails() {
        AdminAuditLogRepository repository = mock(AdminAuditLogRepository.class);
        when(repository.save(any(AdminAuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));
        AdminAuditService service = new AdminAuditService(repository);
        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        AdminAuditLog created = service.record(adminId, "USER_LOCKED", "USER", targetId, "policy");

        assertEquals(adminId, created.getAdminUserId());
        assertEquals("USER_LOCKED", created.getAction());
        assertEquals("USER", created.getTargetType());
        assertEquals(targetId, created.getTargetId());
        assertEquals("policy", created.getDetails());
        verify(repository).save(created);
    }
}
