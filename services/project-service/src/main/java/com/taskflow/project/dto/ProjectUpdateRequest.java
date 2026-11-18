package com.taskflow.project.dto;

import com.taskflow.project.entity.Project.Priority;

import java.time.LocalDateTime;

/**
 * Request DTO cho PATCH {@code /api/v1/projects/{id}} (cập nhật một phần).
 * <p>Tất cả trường đều tùy chọn; service chỉ cập nhật trường không-null.</p>
 *
 * @param name     tên project mới (nếu cung cấp)
 * @param description mô tả mới (nếu cung cấp)
 * @param priority độ ưu tiên mới (nếu cung cấp)
 * @param startDate ngày bắt đầu mới (nếu cung cấp)
 * @param endDate ngày kết thúc mới (nếu cung cấp)
 * @param status trạng thái mới; MVP chỉ cho phép {@code ACTIVE} (nếu cung cấp)
 */
public record ProjectUpdateRequest(
        String name,
        String description,
        Priority priority,
        LocalDateTime startDate,
        LocalDateTime endDate,
        String status
) {}
