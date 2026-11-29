package com.taskflow.organization.repository;

import com.taskflow.organization.entity.MemberStatus;
import com.taskflow.organization.entity.OrgRole;
import com.taskflow.organization.entity.Organization;
import com.taskflow.organization.entity.OrganizationMember;
import com.taskflow.organization.entity.OrganizationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationMemberRepository extends JpaRepository<OrganizationMember, UUID> {

    Optional<OrganizationMember> findByOrganization_IdAndUserId(UUID organizationId, UUID userId);

    boolean existsByOrganizationIdAndUserIdAndStatus(UUID organizationId, UUID userId, MemberStatus status);

    Optional<OrganizationMember> findByOrganizationIdAndUserIdAndStatus(
            UUID organizationId, UUID userId, MemberStatus status);

    List<OrganizationMember> findByOrganizationIdAndStatus(UUID organizationId, MemberStatus status);

    Page<OrganizationMember> findByOrganizationIdAndStatus(
            UUID organizationId, MemberStatus status, Pageable pageable);

    List<OrganizationMember> findByUserIdAndStatus(UUID userId, MemberStatus status);

    @Query("""
            SELECT m.organization
            FROM OrganizationMember m
            WHERE m.userId = :userId
              AND m.status = :memberStatus
              AND m.organization.status = :organizationStatus
            """)
    Page<Organization> findOrganizationsForUser(
            @Param("userId") UUID userId,
            @Param("memberStatus") MemberStatus memberStatus,
            @Param("organizationStatus") OrganizationStatus organizationStatus,
            Pageable pageable);

    @Query(value = """
            SELECT m
            FROM OrganizationMember m
            JOIN FETCH m.organization o
            WHERE m.userId = :userId
              AND m.status = :memberStatus
              AND o.status = :organizationStatus
            ORDER BY o.name ASC, o.id ASC
            """,
            countQuery = """
            SELECT COUNT(m)
            FROM OrganizationMember m
            JOIN m.organization o
            WHERE m.userId = :userId
              AND m.status = :memberStatus
              AND o.status = :organizationStatus
            """)
    Page<OrganizationMember> findActiveMembershipsForUser(
            @Param("userId") UUID userId,
            @Param("memberStatus") MemberStatus memberStatus,
            @Param("organizationStatus") OrganizationStatus organizationStatus,
            Pageable pageable);

    long countByOrganizationIdAndRoleAndStatus(UUID organizationId, OrgRole role, MemberStatus status);

    @Query("""
            SELECT CASE WHEN COUNT(firstMember) > 0 THEN true ELSE false END
            FROM OrganizationMember firstMember
            WHERE firstMember.userId = :firstUserId
              AND firstMember.status = :memberStatus
              AND firstMember.organization.status = :organizationStatus
              AND EXISTS (
                  SELECT secondMember.id
                  FROM OrganizationMember secondMember
                  WHERE secondMember.organization = firstMember.organization
                    AND secondMember.userId = :secondUserId
                    AND secondMember.status = :memberStatus
              )
            """)
    boolean existsSharedActiveOrganization(
            @Param("firstUserId") UUID firstUserId,
            @Param("secondUserId") UUID secondUserId,
            @Param("memberStatus") MemberStatus memberStatus,
            @Param("organizationStatus") OrganizationStatus organizationStatus);
}
