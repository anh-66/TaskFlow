package com.taskflow.task.dto;

import java.util.UUID;

public record InternalProjectMemberResponse(UUID userId, String role) {
}
