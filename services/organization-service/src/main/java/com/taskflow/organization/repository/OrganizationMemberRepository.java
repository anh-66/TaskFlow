package com.taskflow.organization.repository;

import com.taskflow.organization.entity.MemberRole;
import com.taskflow.organization.entity.MemberStatus;
import com.taskflow.organization.entity.OrganizationMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationMemberRepository extends JpaRepository<OrganizationMember, UUID> {

    boolean existsByOrganizationIdAndUserIdAndStatus(UUID organizationId, UUID userId, MemberStatus status);

    Optional<OrganizationMember> findByOrganizationIdAndUserIdAndStatus(
            UUID organizationId, UUID userId, MemberStatus status);

    List<OrganizationMember> findByOrganizationIdAndStatus(UUID organizationId, MemberStatus status);

    List<OrganizationMember> findByUserIdAndStatus(UUID userId, MemberStatus status);

    long countByOrganizationIdAndRoleAndStatus(UUID organizationId, MemberRole role, MemberStatus status);
}
