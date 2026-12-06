package com.taskflow.task.dto;

import com.taskflow.task.entity.TaskPriority;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record TaskUpdateRequest(
        @Size(min = 1, max = 255, message = "title must be between 1 and 255 characters")
        String title,

        @Size(max = 4000, message = "description must be at most 4000 characters")
        String description,

        TaskPriority priority,

        LocalDate startDate,

        LocalDate dueDate,

        @NotNull(message = "version is required")
        Long version
) {
}
