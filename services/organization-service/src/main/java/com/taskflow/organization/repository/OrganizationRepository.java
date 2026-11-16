package com.taskflow.organization.repository;

import com.taskflow.organization.entity.Organization;
import com.taskflow.organization.entity.OrganizationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationRepository extends JpaRepository<Organization, UUID> {

    boolean existsBySlug(String slug);

    Optional<Organization> findByIdAndStatus(UUID id, OrganizationStatus status);

    List<Organization> findByIdInAndStatus(List<UUID> ids, OrganizationStatus status);
}
