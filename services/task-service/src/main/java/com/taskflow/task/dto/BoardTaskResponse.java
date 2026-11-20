package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskPriority;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Thong tin task hien thi tren Kanban board.
 */
public record BoardTaskResponse(
        UUID id,
        String title,
        TaskPriority priority,
        LocalDate dueDate,
        List<UUID> assigneeIds,
        Long version
) {
}
