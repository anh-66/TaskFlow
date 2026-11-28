package com.taskflow.organization.repository;

import com.taskflow.organization.entity.Invitation;
import com.taskflow.organization.entity.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;
import java.util.UUID;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {

    Optional<Invitation> findByTokenHash(String tokenHash);

    Optional<Invitation> findByOrganizationIdAndEmailAndStatus(
            UUID organizationId, String email, InvitationStatus status);

    boolean existsByOrganizationIdAndEmailAndStatus(UUID organizationId, String email, InvitationStatus status);

    boolean existsByOrganizationIdAndEmailAndStatusAndExpiresAtAfter(
            UUID organizationId, String email, InvitationStatus status, LocalDateTime expiresAt);

    Page<Invitation> findByOrganizationIdAndStatus(
            UUID organizationId, InvitationStatus status, Pageable pageable);

    @EntityGraph(attributePaths = "organization")
    List<Invitation> findByEmailIgnoreCaseAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
            String email, InvitationStatus status, LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("""
            UPDATE Invitation i
            SET i.status = com.taskflow.organization.entity.InvitationStatus.EXPIRED
            WHERE i.status = com.taskflow.organization.entity.InvitationStatus.PENDING
              AND i.expiresAt <= :now
            """)
    int markExpiredInvitations(@Param("now") LocalDateTime now);
}
