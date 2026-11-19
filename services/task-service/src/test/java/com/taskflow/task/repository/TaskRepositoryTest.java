package com.taskflow.task.repository;

import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskAssignee;
import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test repository cho Task va TaskAssignee su dung H2 embedded DB.
 * Tat Flyway vi migration SQL la MySQL-specific.
 */
@DataJpaTest
class TaskRepositoryTest {

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TestEntityManager entityManager;

    private String projectId;
    private String userId1;
    private String userId2;

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID().toString();
        userId1 = UUID.randomUUID().toString();
        userId2 = UUID.randomUUID().toString();

        // Tao 5 task trong projectId, trang thai va position khac nhau
        Task t1 = new Task(null, projectId, "Task 1", "Desc 1", TaskStatus.TODO, TaskPriority.MEDIUM,
                null, null, 1.0, userId1);
        Task t2 = new Task(null, projectId, "Task 2", "Desc 2", TaskStatus.IN_PROGRESS, TaskPriority.HIGH,
                null, null, 2.0, userId1);
        Task t3 = new Task(null, projectId, "Task 3", "Desc 3", TaskStatus.TODO, TaskPriority.LOW,
                null, null, 3.0, userId2);
        Task t4 = new Task(null, projectId, "Task 4", "Desc 4", TaskStatus.REVIEW, TaskPriority.URGENT,
                null, null, 4.0, userId1);
        Task t5 = new Task(null, projectId, "Task 5", "Desc 5", TaskStatus.DONE, TaskPriority.MEDIUM,
                null, null, 5.0, userId2);

        taskRepository.save(t1);
        taskRepository.save(t2);
        taskRepository.save(t3);
        taskRepository.save(t4);
        taskRepository.save(t5);
        entityManager.flush();

        // Them assignee: t1 co userId1+userId2, t2 co userId1, t3 co userId2, t4 co userId1, t5 co userId2
        entityManager.persist(new TaskAssignee(null, t1, userId1));
        entityManager.persist(new TaskAssignee(null, t1, userId2));
        entityManager.persist(new TaskAssignee(null, t2, userId1));
        entityManager.persist(new TaskAssignee(null, t3, userId2));
        entityManager.persist(new TaskAssignee(null, t4, userId1));
        entityManager.persist(new TaskAssignee(null, t5, userId2));
        entityManager.flush();
    }

    @Test
    @DisplayName("findByProjectIdWithFilters - tra ve trang phan trang loc theo project_id")
    void findByProjectId_returnsPagedResult() {
        Pageable pageable = PageRequest.of(0, 10);

        var page = taskRepository.findByProjectIdWithFilters(projectId, null, null, pageable);

        assertThat(page.getContent()).hasSize(5);
        assertThat(page.getTotalElements()).isEqualTo(5);
    }

    @Test
    @DisplayName("findByProjectIdWithFilters - loc theo status")
    void findByProjectId_filterByStatus() {
        Pageable pageable = PageRequest.of(0, 10);

        var page = taskRepository.findByProjectIdWithFilters(projectId, TaskStatus.TODO, null, pageable);

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getContent()).allMatch(t -> t.getStatus() == TaskStatus.TODO);
    }

    @Test
    @DisplayName("findByProjectIdWithFilters - loc theo assignee (user_id) va fetch join assignees")
    void findByProjectId_filterByAssignee_fetchesAssignees() {
        Pageable pageable = PageRequest.of(0, 10);

        var page = taskRepository.findByProjectIdWithFilters(projectId, null, userId1, pageable);

        assertThat(page.getContent()).hasSize(3); // t1, t2, t4 co assignee userId1
    }

    @Test
    @DisplayName("findByProjectIdAndStatusOrderByPositionAsc - sap xep theo position tang dan")
    void findByProjectIdAndStatus_orderByPosition() {
        var tasks = taskRepository.findByProjectIdAndStatusOrderByPositionAsc(projectId, TaskStatus.TODO);

        assertThat(tasks).hasSize(2);
        assertThat(tasks.get(0).getPosition()).isLessThan(tasks.get(1).getPosition());
    }

    @Test
    @DisplayName("findMaxPositionByProjectId - tra ve lon nhat position trong project")
    void findMaxPositionByProjectId() {
        var maxPosition = taskRepository.findMaxPositionByProjectId(projectId);

        assertThat(maxPosition).isPresent();
        assertThat(maxPosition.get()).isEqualTo(5.0);
    }

    @Test
    @DisplayName("findAssigneesByTaskId - tra ve danh sach assignee cua task")
    void findAssigneesByTaskId() {
        List<Task> todoTasks = taskRepository.findByProjectIdAndStatusOrderByPositionAsc(projectId, TaskStatus.TODO);
        Task t1 = todoTasks.get(0);

        var assignees = taskRepository.findAssigneesByTaskId(t1.getId());

        assertThat(assignees).hasSize(2);
        assertThat(assignees).extracting(TaskAssignee::getUserId)
                .containsExactlyInAnyOrder(userId1, userId2);
    }
}