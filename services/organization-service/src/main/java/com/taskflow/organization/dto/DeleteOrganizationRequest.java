package com.taskflow.organization.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeleteOrganizationRequest(
        @NotBlank(message = "Vui lòng nhập mật khẩu tài khoản để xác nhận xóa tổ chức")
        @Size(max = 72, message = "Mật khẩu tối đa 72 ký tự")
        String password
) {
}
