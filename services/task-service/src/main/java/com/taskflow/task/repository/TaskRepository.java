package com.taskflow.task.repository;

import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskAssignee;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.entity.TaskPriority;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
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

    @Query("SELECT t.status AS status, COUNT(t.id) AS taskCount FROM Task t WHERE t.projectId = :projectId GROUP BY t.status")
    List<StatusCount> countStatusesByProject(@Param("projectId") String projectId);

    @Query("SELECT t.priority AS priority, COUNT(t.id) AS taskCount FROM Task t WHERE t.projectId = :projectId GROUP BY t.priority")
    List<PriorityCount> countPrioritiesByProject(@Param("projectId") String projectId);

    @Query("SELECT t.projectId AS projectId, COUNT(t.id) AS totalTasks, " +
            "SUM(CASE WHEN t.status = com.taskflow.task.entity.TaskStatus.DONE THEN 1 ELSE 0 END) AS completedTasks, " +
            "SUM(CASE WHEN t.status <> com.taskflow.task.entity.TaskStatus.DONE AND t.dueDate < :today THEN 1 ELSE 0 END) AS overdueTasks, " +
            "SUM(CASE WHEN t.status <> com.taskflow.task.entity.TaskStatus.DONE AND t.dueDate >= :today AND t.dueDate <= :nextWeek THEN 1 ELSE 0 END) AS dueSoonTasks " +
            "FROM Task t WHERE t.projectId = :projectId GROUP BY t.projectId")
    List<ProjectTaskMetrics> getProjectTaskMetrics(
            @Param("projectId") String projectId,
            @Param("today") LocalDate today,
            @Param("nextWeek") LocalDate nextWeek);

    @Query("SELECT t.projectId AS projectId, COUNT(t.id) AS totalTasks, " +
            "SUM(CASE WHEN t.status = com.taskflow.task.entity.TaskStatus.DONE THEN 1 ELSE 0 END) AS completedTasks, " +
            "SUM(CASE WHEN t.status <> com.taskflow.task.entity.TaskStatus.DONE AND t.dueDate < :today THEN 1 ELSE 0 END) AS overdueTasks, " +
            "SUM(CASE WHEN t.status <> com.taskflow.task.entity.TaskStatus.DONE AND t.dueDate >= :today AND t.dueDate <= :nextWeek THEN 1 ELSE 0 END) AS dueSoonTasks " +
            "FROM Task t WHERE t.organizationId = :organizationId AND t.projectId IN :projectIds GROUP BY t.projectId")
    List<ProjectTaskMetrics> getOrganizationProjectTaskMetrics(
            @Param("organizationId") String organizationId,
            @Param("projectIds") List<String> projectIds,
            @Param("today") LocalDate today,
            @Param("nextWeek") LocalDate nextWeek);

    @Query("SELECT t.projectId AS projectId, COUNT(t.id) AS taskCount FROM Task t " +
            "WHERE t.projectId = :projectId AND t.assignees IS EMPTY GROUP BY t.projectId")
    List<ProjectCount> countUnassignedByProject(@Param("projectId") String projectId);

    @Query("SELECT a.userId AS userId, COUNT(t.id) AS totalTasks, " +
            "SUM(CASE WHEN t.status <> com.taskflow.task.entity.TaskStatus.DONE THEN 1 ELSE 0 END) AS activeTasks " +
            "FROM Task t JOIN t.assignees a WHERE t.projectId = :projectId GROUP BY a.userId")
    List<MemberTaskMetrics> getProjectMemberTaskMetrics(@Param("projectId") String projectId);

    @Query("SELECT a.userId AS userId, COUNT(t.id) AS totalTasks, " +
            "SUM(CASE WHEN t.status <> com.taskflow.task.entity.TaskStatus.DONE THEN 1 ELSE 0 END) AS activeTasks " +
            "FROM Task t JOIN t.assignees a WHERE t.organizationId = :organizationId " +
            "AND t.projectId IN :projectIds GROUP BY a.userId")
    List<MemberTaskMetrics> getOrganizationMemberTaskMetrics(
            @Param("organizationId") String organizationId,
            @Param("projectIds") List<String> projectIds);

    @Query("SELECT DISTINCT t FROM Task t JOIN FETCH t.assignees a WHERE a.userId = :userId ORDER BY t.status, t.dueDate, t.createdAt")
    List<Task> findAllAssignedToUser(@Param("userId") String userId);

    @Query("SELECT COUNT(DISTINCT t.id) FROM Task t JOIN t.assignees a WHERE a.userId = :userId " +
            "AND t.status = com.taskflow.task.entity.TaskStatus.DONE AND t.completedAt >= :since")
    long countCompletedByAssigneeSince(@Param("userId") String userId, @Param("since") java.time.Instant since);

    @Query(value = "SELECT AVG(TIMESTAMPDIFF(SECOND, created_at, completed_at)) FROM tasks " +
            "WHERE project_id = :projectId AND status = 'DONE' AND completed_at IS NOT NULL", nativeQuery = true)
    Double findAverageCycleTimeSeconds(@Param("projectId") String projectId);

    @Query(value = "SELECT COUNT(*) FROM tasks WHERE project_id = :projectId " +
            "AND status = 'DONE' AND completed_at IS NOT NULL", nativeQuery = true)
    long countCycleTimeSamples(@Param("projectId") String projectId);

    @Modifying
    @Query("UPDATE Task t SET t.organizationId = :organizationId WHERE t.projectId = :projectId AND t.organizationId IS NULL")
    int backfillOrganizationIdForProject(
            @Param("projectId") String projectId,
            @Param("organizationId") String organizationId);

    @Modifying
    @Query("UPDATE Task t SET t.organizationId = :organizationId WHERE t.projectId IN :projectIds AND t.organizationId IS NULL")
    int backfillOrganizationIdForProjects(
            @Param("projectIds") List<String> projectIds,
            @Param("organizationId") String organizationId);

    interface StatusCount {
        TaskStatus getStatus();
        Long getTaskCount();
    }

    interface PriorityCount {
        TaskPriority getPriority();
        Long getTaskCount();
    }

    interface ProjectTaskMetrics {
        String getProjectId();
        Long getTotalTasks();
        Long getCompletedTasks();
        Long getOverdueTasks();
        Long getDueSoonTasks();
    }

    interface ProjectCount {
        String getProjectId();
        Long getTaskCount();
    }

    interface MemberTaskMetrics {
        String getUserId();
        Long getTotalTasks();
        Long getActiveTasks();
    }

}
