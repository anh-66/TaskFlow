package com.taskflow.project.repository;

import com.taskflow.project.entity.Project;
import com.taskflow.project.entity.ProjectStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repository cho entity {@link Project}.
 * Chỉ truy cập bảng projects của project_db (database per service).
 */
@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID> {

    /** Lấy trang project theo organization_id. */
    Page<Project> findByOrganizationId(UUID organizationId, Pageable pageable);

    List<Project> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);

    /** Lấy trang project theo organization_id và status. */
    Page<Project> findByOrganizationIdAndStatus(UUID organizationId, ProjectStatus status, Pageable pageable);

    /** Lấy trang project theo danh sách id và organization_id. */
    Page<Project> findByIdInAndOrganizationId(List<UUID> ids, UUID organizationId, Pageable pageable);

    /** Lấy trang project theo danh sách id, organization_id và status. */
    Page<Project> findByIdInAndOrganizationIdAndStatus(List<UUID> ids, UUID organizationId, ProjectStatus status, Pageable pageable);
}
