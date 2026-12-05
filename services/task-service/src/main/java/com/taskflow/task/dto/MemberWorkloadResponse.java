package com.taskflow.task.dto;

import java.util.UUID;

public record MemberWorkloadResponse(UUID userId, long taskCount, long activeTaskCount) {
}
