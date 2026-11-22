package com.taskflow.auth.dto;

import java.util.UUID;

/**
 * Thông tin tối thiểu về người dùng trả về bởi {@code POST /api/v1/users/lookup}.
 * <p>
 * Chỉ trả về {@code id} và {@code displayName}. KHÔNG trả email hay trạng thái
 * để tránh lộ thông tin nhạy cảm cho người lạ.
 */
public record LookupUserResponse(
        UUID id,
        String displayName
) {
}
