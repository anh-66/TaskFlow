package com.taskflow.project.gateway;

import com.taskflow.common.exception.ServiceUnavailableException;
import com.taskflow.project.client.OrganizationClient;
import com.taskflow.project.dto.OrgMembership;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/**
 * Bọc {@link OrganizationClient} để cung cấp giao diện sạch và thống nhất cho Project Service.
 *
 * <p>Hành vi:
 * <ul>
 *   <li>Gọi Organization Service; nếu thành viên tồn tại, trả về {@link Optional#of(Object)} với {@link OrgMembership}.</li>
 *   <li>Gọi thành công nhưng Organization Service trả về 404: trả về {@link Optional#empty()}.</li>
 *   <li>Lỗi mạng, timeout, 5xx: ném {@link ServiceUnavailableException} (HTTP 503).</li>
 * </ul>
 */
@Service
public class OrganizationGateway {

    private final OrganizationClient organizationClient;

    public OrganizationGateway(OrganizationClient organizationClient) {
        this.organizationClient = organizationClient;
    }

    /**
     * Kiểm tra người dùng có phải thành viên hoạt động của tổ chức {@code orgId} không.
     *
     * @param orgId định danh tổ chức.
     * @param userId  định danh người dùng.
     * @return {@link Optional#of(Object)} nếu tồn tại; {@link Optional#empty()} nếu không tồn tại (404).
     * @throws ServiceUnavailableException nếu Organization Service không truy cập được (mạng/5xx/timeout).
     */
    public Optional<OrgMembership> getMember(UUID orgId, UUID userId) {
        try {
            OrgMembership membership = organizationClient.getMember(orgId, userId);
            return Optional.ofNullable(membership);
        } catch (feign.FeignException e) {
            // Lỗi mạng / timeout / 4xx không thuộc 404 (ví dụ 401/403, 5xx sẽ ném ngay trước khi decode).
            throw new ServiceUnavailableException("Organization service unavailable", e);
        }
    }
}
