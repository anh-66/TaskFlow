package com.taskflow.notification.controller;

import com.taskflow.notification.dto.TaskAssignedNotificationRequest;
import com.taskflow.notification.dto.DirectMessageNotificationRequest;
import com.taskflow.notification.dto.NotificationEventRequest;
import com.taskflow.notification.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/notifications")
public class InternalNotificationController {

    private final NotificationService notificationService;

    public InternalNotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @PostMapping("/task-assigned")
    @ResponseStatus(HttpStatus.CREATED)
    public void taskAssigned(@Valid @RequestBody TaskAssignedNotificationRequest request) {
        notificationService.createTaskAssigned(request);
    }

    @PostMapping("/direct-message")
    @ResponseStatus(HttpStatus.CREATED)
    public void directMessage(@Valid @RequestBody DirectMessageNotificationRequest request) {
        notificationService.createDirectMessage(request);
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    public void event(@Valid @RequestBody NotificationEventRequest request) {
        notificationService.createEvent(request);
    }
}
