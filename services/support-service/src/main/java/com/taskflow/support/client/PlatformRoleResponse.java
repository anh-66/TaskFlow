package com.taskflow.support.client;

import java.util.UUID;

public record PlatformRoleResponse(UUID userId, String platformRole, String status) {
}
