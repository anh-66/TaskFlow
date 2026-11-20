package com.taskflow.task.repository;

import com.taskflow.task.entity.WorkflowColumn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Truy cap bang workflow_columns trong task_db.
 */
@Repository
public interface WorkflowColumnRepository extends JpaRepository<WorkflowColumn, String> {

    boolean existsByProjectIdAndCode(String projectId, String code);

    Optional<WorkflowColumn> findByProjectIdAndCode(String projectId, String code);

    long countByProjectId(String projectId);

    List<WorkflowColumn> findByProjectId(String projectId);

    List<WorkflowColumn> findByProjectIdOrderByPositionAsc(String projectId);
}