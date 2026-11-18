package com.taskflow.project.service;

import com.taskflow.project.entity.Project;

import java.util.Objects;

/**
 * Ngữ cảnh quyền truy cập project được trả về bởi
 * {@link ProjectAccessService#requireProjectAccess(UUID, UUID)}.
 *
 * <p>Chứa đủ thông tin để các endpoint sau tái sử dụng mà không tra cứu lại project:
 * {@code project} (đã xác định tồn tại), {@code orgRole} (vai trò của user trong tổ chức)
 * và {@code projectRole} (vai trò của user trong project, {@code null} nếu user không phải
 * thành viên project, ví dụ organization owner).
 *
 * <p>Lớp này chỉ dùng nội bộ service layer, KHÔNG được expose ra API (API luôn dùng DTO).
 */
public record ProjectAccessContext(
        Project project,
        String orgRole,
        String projectRole
) {
    public ProjectAccessContext {
        Objects.requireNonNull(project, "project must not be null");
        Objects.requireNonNull(orgRole, "orgRole must not be null");
    }
}
