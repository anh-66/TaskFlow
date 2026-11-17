package com.taskflow.project.service;

import com.taskflow.project.client.OrgMembership;
import com.taskflow.project.gateway.OrganizationGateway;
import com.taskflow.project.exception.ServiceUnavailableException;
import com.taskflow.project.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Lớp chứa logic quyền duy nhất cho Project Service.
 *
 * <p>Các phương thức:
 * <ul>
 *   <li>{@link #requireOrgMember(UUID, UUID)}: kiểm tra user là thành viên ACTIVE của org</li>
 *   <li>{@link #canCreateProject(String)}: kiểm tra chính sách tạo project theo org role</li>
 * </ul>
 */
@Service
public class ProjectAccessService {

    private final OrganizationGateway organizationGateway;

    public ProjectAccessService(OrganizationGateway organizationGateway) {
        this.organizationGateway = organizationGateway;
    }

    /**
     * Kiểm tra xem user có phải thành viên hoạt động của organization không.
     *
     * @param orgId định danh tổ chức.
     * @param userId định danh người dùng.
     * @return OrgMembership nếu user là thành viên ACTIVE.
     * @throws ResourceNotFoundException nếu user không phải thành viên của org (403).
     * @throws ServiceUnavailableException nếu Organization Service không truy cập được (503).
     */
    @Transactional(readOnly = true)
    public OrgMembership requireOrgMember(UUID orgId, UUID userId) {
        Optional<OrgMembership> membershipOptional = organizationGateway.getMember(orgId, userId);

        if (membershipOptional.isEmpty()) {
            throw new ResourceNotFoundException(
                    "User " + userId + " is not a member of organization " + orgId);
        }

        OrgMembership membership = membershipOptional.get();

        if (!"ACTIVE".equalsIgnoreCase(membership.status())) {
            throw new ResourceNotFoundException(
                    "User " + userId + " is not an active member of organization " + orgId
                            + " (current status: " + membership.status() + ")");
        }

        return membership;
    }

    /**
     * Kiểm tra xem org role có đủ quyền tạo project không.
     * <p>MVP: hỗ trợ cả ORGANIZATION_OWNER và MEMBER.</p>
     *
     * @param orgRole org role của user (OrgRole.ORGANIZATION_OWNER hoặc OrgRole.MEMBER).
     * @return true nếu có quyền, false nếu không.
     */
    public boolean canCreateProject(String orgRole) {
        if (orgRole == null) {
            return false;
        }
        String upperRole = orgRole.toUpperCase();
        return "ORGANIZATION_OWNER".equals(upperRole) || "MEMBER".equals(upperRole);
    }
}
