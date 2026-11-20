package com.taskflow.task.dto;

import java.util.List;

/**
 * Phan hoi Kanban board cua mot project.
 */
public record BoardResponse(
        List<BoardColumnResponse> columns
) {
}
