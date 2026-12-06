package com.taskflow.task.repository;

import com.taskflow.task.entity.TaskStatusHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.time.Instant;

public interface TaskStatusHistoryRepository extends JpaRepository<TaskStatusHistory, String> {

    List<TaskStatusHistory> findByProjectIdAndChangedAtGreaterThanEqualOrderByChangedAtAsc(
            String projectId, Instant changedAt);

    Page<TaskStatusHistory> findByProjectIdOrderByChangedAtDesc(String projectId, Pageable pageable);

    @Query(
            value = """
                    SELECT h FROM TaskStatusHistory h
                    WHERE h.projectId = :projectId
                      AND EXISTS (
                          SELECT a.id FROM TaskAssignee a
                          WHERE a.task.id = h.taskId AND a.userId = :userId
                      )
                    ORDER BY h.changedAt DESC
                    """,
            countQuery = """
                    SELECT COUNT(h) FROM TaskStatusHistory h
                    WHERE h.projectId = :projectId
                      AND EXISTS (
                          SELECT a.id FROM TaskAssignee a
                          WHERE a.task.id = h.taskId AND a.userId = :userId
                      )
                    """
    )
    Page<TaskStatusHistory> findByProjectIdAndAssigneeOrderByChangedAtDesc(
            @Param("projectId") String projectId,
            @Param("userId") String userId,
            Pageable pageable);
}
