package com.taskflow.task.repository;

import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskAssignee;
import com.taskflow.task.entity.TaskStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Truy cap bang tasks va cac bang lien quan (task_assignees) trong task_db.
 * Chi quyet trong task_db (database per service).
 */
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

@Repository
public interface TaskRepository extends JpaRepository<Task, String>, JpaSpecificationExecutor<Task> {

    Optional<Task> findById(String id);

    /**
     * Danh sach task theo project, phan trang, loc theo status va assignee (user_id).
     * Dung LEFT JOIN FETCH de tai danh sach assignee cung luc, tranh N+1.
     * EXISTS dung de loc assignee khong che bien tap assignee duoc fetch ve.
     */
    @Query("""
        SELECT DISTINCT t FROM Task t
        LEFT JOIN FETCH t.assignees
        WHERE t.projectId = :projectId
          AND (:status IS NULL OR t.status = :status)
          AND (:userId IS NULL OR EXISTS (
              SELECT 1 FROM TaskAssignee a WHERE a.task.id = t.id AND a.userId = :userId
          ))
        ORDER BY t.position ASC, t.createdAt ASC""")
    Page<Task> findByProjectIdWithFilters(
            @Param("projectId") String projectId,
            @Param("status") TaskStatus status,
            @Param("userId") String userId,
            Pageable pageable);

    /**
     * Tat ca task cua project theo status, sap xep tang dan theo position.
     */
    @Query("SELECT t FROM Task t WHERE t.projectId = :projectId AND t.status = :status ORDER BY t.position ASC")
    List<Task> findByProjectIdAndStatusOrderByPositionAsc(
            @Param("projectId") String projectId,
            @Param("status") TaskStatus status);

    /**
     * Max position cua task trong mot project (dung de sap xep task moi them vao cuoi danh sach).
     */
    @Query("SELECT MAX(t.position) FROM Task t WHERE t.projectId = :projectId")
    Optional<Double> findMaxPositionByProjectId(@Param("projectId") String projectId);

    /**
     * Lay tat ca task cua mot project kem assignees (tranh N+1) sap xep tang dan theo position.
     */
    @Query("""
        SELECT DISTINCT t FROM Task t
        LEFT JOIN FETCH t.assignees
        WHERE t.projectId = :projectId
        ORDER BY t.position ASC, t.createdAt ASC""")
    List<Task> findByProjectIdWithAssigneesOrderByPositionAsc(@Param("projectId") String projectId);

    @Query("""
        SELECT DISTINCT t FROM Task t
        LEFT JOIN FETCH t.assignees
        WHERE t.status <> com.taskflow.task.entity.TaskStatus.DONE
          AND t.dueDate IS NOT NULL
          AND t.dueDate >= :today
          AND t.dueDate <= :tomorrow
          AND (t.dueNotifiedDate IS NULL OR t.dueNotifiedDate < :today)""")
    List<Task> findTasksDueSoonForNotification(
            @Param("today") LocalDate today,
            @Param("tomorrow") LocalDate tomorrow);

    /**
     * Tim danh sach assignee cua mot task (dung de tranh N+1 khi lay theo lot nhieu task).
     */
    @Query("SELECT a FROM TaskAssignee a WHERE a.task.id = :taskId ORDER BY a.assignedAt ASC")
    List<TaskAssignee> findAssigneesByTaskId(@Param("taskId") String taskId);
}