package com.taskflow.project.dto;

import java.util.UUID;

public record InternalProjectMemberResponse(
        UUID userId,
        String role) {
}
