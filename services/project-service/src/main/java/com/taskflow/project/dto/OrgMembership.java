package com.taskflow.project.dto;

/**
 * Kết quả kiểm tra thành viên của Organization Service.
 *
 * <p>Không chứa organizationId / userId vì client chỉ cần biết user có tồn tại
 * và là thành viên hợp lệ hay không, cùng với vai trò và trạng thái ở cấp Organization Service.</p>
 *
 * @param role vai trò của người dùng trong tổ chức (COMPANY_ADMIN, MEMBER, ...).
 * @param status trạng thái thành viên (VÍ DỤ: ACTIVE / INACTIVE / INVITED).
 */
public record OrgMembership(
        String role,
        String status) {
}
