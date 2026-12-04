package com.taskflow.task.client;

import com.taskflow.task.dto.NotificationEventRequest;
import com.taskflow.task.dto.TaskAssignedNotificationRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "notification-service",
        url = "${notification-service.url}",
        configuration = ProjectFeignConfiguration.class
)
public interface NotificationClient {

    @PostMapping("/internal/notifications/task-assigned")
    void createTaskAssigned(@RequestBody TaskAssignedNotificationRequest request);

    @PostMapping("/internal/notifications/events")
    void createEvent(@RequestBody NotificationEventRequest request);
}
