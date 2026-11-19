package com.taskflow.task.repository;

import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Test @Version (optimistic locking) cho Task entity.
 * Hai luu luong cap nhat cung mot ban goc -> lan thu hai bi ObjectOptimisticLockingFailureException.
 */
@DataJpaTest
class TaskOptimisticLockTest {

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("Hai luu cung ban goc -> lan thu 2 bi ObjectOptimisticLockingFailureException")
    void concurrentUpdate_throwsOptimisticLockingException() {
        // Given: luu task ban dau (version = 0)
        Task original = new Task(null, "project-1", "Task co ban", "Mo ta",
                TaskStatus.TODO, TaskPriority.MEDIUM, null, null, 1.0, "user-1");
        taskRepository.save(original);
        entityManager.flush();
        entityManager.clear(); // xoa persistence context de load lai moi

        // When: tai hai ban sao cua cung mot task (ca hai version = 0)
        Task copy1 = taskRepository.findById(original.getId()).orElseThrow();
        Task copy2 = taskRepository.findById(original.getId()).orElseThrow();
        entityManager.detach(copy1);
        entityManager.detach(copy2); // ca hai deu khoi persistence context

        // Cap nhat va luu ban sao 1 (version tang len 1)
        copy1.setTitle("Cap nhat bang copy 1");
        Task saved1 = taskRepository.save(copy1);
        entityManager.flush();
        assertThat(saved1.getVersion()).isEqualTo(1L);

        // Cap nhat va luu ban sao 2 (con version = 0, bi out-of-date)
        copy2.setTitle("Cap nhat bang copy 2");
        assertThatThrownBy(() -> {
            taskRepository.save(copy2);
            entityManager.flush();
        }).isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}