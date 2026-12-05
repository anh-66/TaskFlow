package com.taskflow.project.repository;

import com.taskflow.project.entity.ProjectMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository cho entity {@link ProjectMember}.
 */
@Repository
public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {

    boolean existsByProjectIdAndUserId(UUID projectId, UUID userId);

    void deleteByProjectIdAndUserId(UUID projectId, UUID userId);

    void deleteByProjectId(UUID projectId);

    /**
     * Lấy các bản ghi thành viên của một nhóm project (dùng để tránh N+1 khi gán myProjectRole).
     */
    List<ProjectMember> findByProjectIdInAndUserIdAndStatus(
            List<UUID> projectIds,
            UUID userId,
            ProjectMember.ProjectMemberStatus status);

    /**
     * Lấy tất cả project mà user đang là thành viên (dùng cho phân quyền Member).
     */
    List<ProjectMember> findByUserIdAndStatus(
            UUID userId,
            ProjectMember.ProjectMemberStatus status);

    /** Lấy thành viên của user trong một project (dùng để xác định myProjectRole). */
    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    /**
     * Lấy tất cả thành viên của một project (dùng cho GET /{id}/members).
     * Bao gồm cả ACTIVE và REMOVED.
     */
    List<ProjectMember> findByProjectId(UUID projectId);

    List<ProjectMember> findByProjectIdAndStatus(UUID projectId, ProjectMember.ProjectMemberStatus status);

    /**
     * Đếm số thành viên có role cụ thể trong project.
     * Dùng để chặn xóa/đổi role PM cuối cùng.
     */
    long countByProjectIdAndRole(UUID projectId, ProjectMember.ProjectMemberRole role);
}
