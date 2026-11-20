package com.taskflow.task.dto;

import java.util.List;
import java.util.UUID;

/**
 * Body cho PUT /api/v1/tasks/{id}/assignees.
 * assigneeIds rong = bo giao; MVP toi da 1 phan tu.
 */
public record TaskAssigneeRequest(List<UUID> assigneeIds) {
}
