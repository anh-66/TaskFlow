package com.taskflow.auth.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * Yêu cầu tra cứu hồ sơ người dùng theo danh sách ID.
 * <p>
 * Giới hạn: tối đa 100 ID mỗi lần gọi, danh sách không được rỗng.
 * ID không tồn tại sẽ bị bỏ qua (không báo lỗi).
 */
public record LookupRequest(
        @NotEmpty(message = "ids is required")
        @Size(max = 100, message = "ids must contain at most 100 elements")
        List<UUID> ids
) {
}
