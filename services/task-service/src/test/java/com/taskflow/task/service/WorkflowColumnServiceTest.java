package com.taskflow.task.service;

import com.taskflow.task.entity.WorkflowColumn;
import com.taskflow.task.repository.WorkflowColumnRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Test WorkflowColumnService.ensureDefaultColumns su dung H2 embedded DB.
 * Tat Flyway vi migration SQL la MySQL-specific.
 */
@DataJpaTest
@Import(WorkflowColumnService.class)
class WorkflowColumnServiceTest {

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }

    @Autowired
    private WorkflowColumnRepository workflowColumnRepository;

    @Autowired
    private WorkflowColumnService workflowColumnService;

    @Test
    @DisplayName("Goi nhieu lan van chi co 4 cot mac dinh (idempotent)")
    void ensureDefaultColumns_idempotent() {
        String projectId = UUID.randomUUID().toString();

        workflowColumnService.ensureDefaultColumns(projectId);
        workflowColumnService.ensureDefaultColumns(projectId);
        workflowColumnService.ensureDefaultColumns(projectId);

        long count = workflowColumnRepository.countByProjectId(projectId);
        assertThat(count).isEqualTo(4);

        var columns = workflowColumnRepository.findByProjectId(projectId);
        assertThat(columns).extracting(WorkflowColumn::getCode)
                .containsExactlyInAnyOrder("TODO", "IN_PROGRESS", "REVIEW", "DONE");
        assertThat(columns).extracting(WorkflowColumn::getPosition)
                .containsExactlyInAnyOrder(1, 2, 3, 4);
        assertThat(columns).filteredOn(WorkflowColumn::getCode, "DONE")
                .first()
                .satisfies(c -> assertThat(c.getIsDone()).isTrue());
    }

    @Test
    @DisplayName("Goi song song khong loi va van chi co 4 cot (race-safe)")
    void ensureDefaultColumns_concurrent() throws Exception {
        String projectId = UUID.randomUUID().toString();
        int threadCount = 10;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger failures = new AtomicInteger(0);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    workflowColumnService.ensureDefaultColumns(projectId);
                } catch (Exception ex) {
                    failures.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        boolean finished = latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(finished).isTrue();
        assertThat(failures.get()).isZero();

        long count = workflowColumnRepository.countByProjectId(projectId);
        assertThat(count).isEqualTo(4);
    }
}