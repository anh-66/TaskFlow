package com.taskflow.task.dto;

import java.util.List;

/**
 * Mot cot Kanban tren board kem danh sach task da gioi han va co truncated.
 */
public record BoardColumnResponse(
        String code,
        String name,
        Integer position,
        Boolean isDone,
        Boolean truncated,
        List<BoardTaskResponse> tasks
) {
}
