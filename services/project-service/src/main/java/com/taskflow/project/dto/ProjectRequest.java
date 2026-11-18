package com.taskflow.project.dto;

import com.taskflow.project.entity.Project.Priority;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Request DTO cho CREATE project.
 * <p>D endDate >= startDate, ngược lại => 422.</p>
 */
public record ProjectRequest(
        @NotBlank(message = "Name is required")
        String name,

        String description,

        @NotNull(message = "Priority is required")
        Priority priority,

        @NotNull(message = "Start date is required")
        @Future(message = "Start date must be in the future")
        LocalDateTime startDate,

        @NotNull(message = "End date is required")
        @Future(message = "End date must be in the future")
        LocalDateTime endDate
) {
}
