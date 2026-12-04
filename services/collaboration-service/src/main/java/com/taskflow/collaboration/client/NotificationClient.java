package com.taskflow.collaboration.client;

import com.taskflow.collaboration.dto.DirectMessageNotificationRequest;
import com.taskflow.collaboration.dto.NotificationEventRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "notification-service",
        url = "${notification-service.url}",
        configuration = InternalTokenFeignConfiguration.class)
public interface NotificationClient {

    @PostMapping("/internal/notifications/direct-message")
    void createDirectMessage(@RequestBody DirectMessageNotificationRequest request);

    @PostMapping("/internal/notifications/events")
    void createEvent(@RequestBody NotificationEventRequest request);
}
