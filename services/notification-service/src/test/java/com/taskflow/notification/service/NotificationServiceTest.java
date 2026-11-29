package com.taskflow.notification.service;

import com.taskflow.notification.dto.DirectMessageNotificationRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void createsDirectMessageNotificationForRecipient() {
        UUID recipientId = UUID.randomUUID();
        UUID senderId = UUID.randomUUID();
        UUID conversationId = UUID.randomUUID();
        ArgumentCaptor<Object[]> parameters = ArgumentCaptor.forClass(Object[].class);

        notificationService.createDirectMessage(
                new DirectMessageNotificationRequest(recipientId, senderId, conversationId));

        verify(jdbcTemplate).update(contains("'DIRECT_MESSAGE'"), parameters.capture());
        assertEquals(recipientId.toString(), parameters.getValue()[1]);
        assertEquals(conversationId.toString(), parameters.getValue()[2]);
        assertEquals(senderId.toString(), parameters.getValue()[3]);
    }
}
