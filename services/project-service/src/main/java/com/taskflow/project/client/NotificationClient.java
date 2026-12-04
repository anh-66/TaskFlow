package com.taskflow.project.client;

import com.taskflow.project.dto.NotificationEventRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "notification-service",
        url = "${notification-service.url}",
        configuration = InternalTokenFeignConfiguration.class)
public interface NotificationClient {

    @PostMapping("/internal/notifications/events")
    void createEvent(@RequestBody NotificationEventRequest request);
}
