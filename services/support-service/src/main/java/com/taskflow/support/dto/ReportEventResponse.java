package com.taskflow.support.dto;

import com.taskflow.support.entity.ReportEvent;
import com.taskflow.support.entity.ReportEventType;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReportEventResponse(
        UUID id,
        UUID actorUserId,
        ReportEventType eventType,
        String oldValue,
        String newValue,
        LocalDateTime createdAt) {

    public static ReportEventResponse from(ReportEvent event) {
        return new ReportEventResponse(
                event.getId(),
                event.getActorUserId(),
                event.getEventType(),
                event.getOldValue(),
                event.getNewValue(),
                event.getCreatedAt());
    }
}
