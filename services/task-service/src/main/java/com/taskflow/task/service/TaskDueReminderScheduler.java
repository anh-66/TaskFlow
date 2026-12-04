package com.taskflow.task.service;

import com.taskflow.task.client.NotificationClient;
import com.taskflow.task.dto.NotificationEventRequest;
import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskAssignee;
import com.taskflow.task.repository.TaskRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Quét định kỳ các task sắp đến hạn (hôm nay hoặc ngày mai, chưa DONE) để gửi thông báo TASK_DUE_SOON.
 */
@Component
public class TaskDueReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(TaskDueReminderScheduler.class);
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final TaskRepository taskRepository;
    private final NotificationClient notificationClient;

    public TaskDueReminderScheduler(TaskRepository taskRepository, NotificationClient notificationClient) {
        this.taskRepository = taskRepository;
        this.notificationClient = notificationClient;
    }

    @Scheduled(fixedDelayString = "${taskflow.due-reminder-interval-ms:300000}", initialDelay = 30000)
    @Transactional
    public void sendDueSoonReminders() {
        LocalDate today = LocalDate.now(DEFAULT_ZONE);
        LocalDate tomorrow = today.plusDays(1);

        List<Task> dueSoonTasks = taskRepository.findTasksDueSoonForNotification(today, tomorrow);
        for (Task task : dueSoonTasks) {
            Set<UUID> recipients = new HashSet<>();
            for (TaskAssignee assignee : task.getAssignees()) {
                recipients.add(UUID.fromString(assignee.getUserId()));
            }
            if (recipients.isEmpty() && task.getCreatedBy() != null && !task.getCreatedBy().isBlank()) {
                recipients.add(UUID.fromString(task.getCreatedBy()));
            }

            boolean sentAny = false;
            for (UUID recipientId : recipients) {
                try {
                    notificationClient.createEvent(new NotificationEventRequest(
                            recipientId,
                            "TASK_DUE_SOON",
                            UUID.fromString(task.getId()),
                            task.getTitle(),
                            UUID.fromString(task.getProjectId()),
                            null,
                            null,
                            task.getDueDate().toString()));
                    sentAny = true;
                } catch (Exception ex) {
                    log.warn("Failed to send due-soon notification for task {} to {}: {}",
                            task.getId(), recipientId, ex.getMessage());
                }
            }

            if (sentAny || recipients.isEmpty()) {
                task.setDueNotifiedDate(today);
                taskRepository.save(task);
            }
        }
    }
}
