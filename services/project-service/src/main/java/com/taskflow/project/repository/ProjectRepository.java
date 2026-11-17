package com.taskflow.project.repository;

import com.taskflow.project.entity.MemberStatus;
import com.taskflow.project.entity.Project;
import com.taskflow.project.entity.ProjectStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID> {

    /**
     * Danh sách project của một organization, phân trang, lọc theo status.
     * Chi tham chiếu organization_id (không JOIN sang organization_service).
     */
    Page<Project> findByOrganizationIdAndStatus(UUID organizationId, ProjectStatus status, Pageable pageable);

    /**
     * Danh sách project mà user là thành viên co status trong mot organization (phan trang).
     * Su dung @EntityGraph de fetch members cung mot luc, tranh N+1 khi truy cap project.getMembers().
     */
    @EntityGraph(attributePaths = "members")
    Page<Project> findByMembers_UserIdAndMembers_StatusAndOrganizationId(
            UUID userId, MemberStatus status, UUID organizationId, Pageable pageable);
}