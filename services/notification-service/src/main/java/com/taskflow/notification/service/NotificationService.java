package com.taskflow.notification.service;

import com.taskflow.notification.exception.NotificationNotFoundException;
import com.taskflow.notification.dto.NotificationResponse;
import com.taskflow.notification.dto.TaskAssignedNotificationRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private final JdbcTemplate jdbcTemplate;

    public NotificationService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void createTaskAssigned(TaskAssignedNotificationRequest request) {
        jdbcTemplate.update("""
                INSERT INTO notifications (
                    id, recipient_user_id, notification_type, task_id, task_name,
                    project_id, organization_id, created_at, read_at
                ) VALUES (?, ?, 'TASK_ASSIGNED', ?, ?, ?, ?, ?, NULL)
                """,
                UUID.randomUUID().toString(),
                request.recipientUserId().toString(),
                request.taskId().toString(),
                request.taskName(),
                request.projectId().toString(),
                request.organizationId().toString(),
                Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC)));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listForUser(UUID userId) {
        return jdbcTemplate.query("""
                SELECT id, notification_type, task_id, task_name, project_id,
                       organization_id, created_at, read_at
                FROM notifications
                WHERE recipient_user_id = ?
                ORDER BY created_at DESC
                LIMIT 50
                """,
                (resultSet, rowNum) -> new NotificationResponse(
                        UUID.fromString(resultSet.getString("id")),
                        resultSet.getString("notification_type"),
                        UUID.fromString(resultSet.getString("task_id")),
                        resultSet.getString("task_name"),
                        UUID.fromString(resultSet.getString("project_id")),
                        UUID.fromString(resultSet.getString("organization_id")),
                        resultSet.getTimestamp("created_at").toLocalDateTime(),
                        resultSet.getTimestamp("read_at") == null
                                ? null
                                : resultSet.getTimestamp("read_at").toLocalDateTime()),
                userId.toString());
    }

    @Transactional
    public void markAsRead(UUID userId, UUID notificationId) {
        int updated = jdbcTemplate.update("""
                UPDATE notifications
                SET read_at = ?
                WHERE id = ? AND recipient_user_id = ? AND read_at IS NULL
                """,
                Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC)),
                notificationId.toString(),
                userId.toString());
        if (updated == 0) {
            Integer exists = jdbcTemplate.queryForObject("""
                    SELECT COUNT(*) FROM notifications
                    WHERE id = ? AND recipient_user_id = ?
                    """, Integer.class, notificationId.toString(), userId.toString());
            if (exists == null || exists == 0) {
                throw new NotificationNotFoundException();
            }
        }
    }
}
