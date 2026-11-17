package com.taskflow.project.repository;

import com.taskflow.project.entity.ProjectMember;
import com.taskflow.project.entity.ProjectRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {

    /**
     * Tim membership theo (projectId, userId).
     */
    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    /**
     * Dem so luong thanh vien co role PROJECT_MANAGER cua mot project.
     */
    Long countByProjectIdAndRole(UUID projectId, ProjectRole role);
}