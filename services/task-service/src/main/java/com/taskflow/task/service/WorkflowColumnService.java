package com.taskflow.task.service;

import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.entity.WorkflowColumn;
import com.taskflow.task.repository.WorkflowColumnRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Nghiep vu quan ly workflow column (kanban column) cua project.
 */
@Service
public class WorkflowColumnService {

    private static final List<ColumnDefinition> DEFAULT_COLUMNS = List.of(
            new ColumnDefinition(TaskStatus.TODO.name(), "To Do", 1, false),
            new ColumnDefinition(TaskStatus.IN_PROGRESS.name(), "In Progress", 2, false),
            new ColumnDefinition(TaskStatus.REVIEW.name(), "Review", 3, false),
            new ColumnDefinition(TaskStatus.DONE.name(), "Done", 4, true)
    );

    /**
     * Lock per projectId de chong race condition goi song song cung mot project
     * trong cung mot JVM instance. UNIQUE(project_id, code) o database chong
     * race condition o cap phan tan (nhieu instance service).
     */
    private final Map<String, Object> projectLocks = new ConcurrentHashMap<>();

    private final WorkflowColumnRepository workflowColumnRepository;

    public WorkflowColumnService(WorkflowColumnRepository workflowColumnRepository) {
        this.workflowColumnRepository = workflowColumnRepository;
    }

    private Object lockFor(String projectId) {
        return projectLocks.computeIfAbsent(projectId, id -> new Object());
    }

    /**
     * Dam bao project co 4 cot mac dinh (TODO, IN_PROGRESS, REVIEW, DONE).
     * Idempotent: neu cot da ton tai (theo UNIQUE project_id + code) se bo qua.
     * An tiet voi goi song song: dung synchronized lock per projectId.
     *
     * @return danh sach cot da duoc dam bao ton tai (4 cot mac dinh)
     */
    @Transactional
    public List<WorkflowColumn> ensureDefaultColumns(String projectId) {
        synchronized (lockFor(projectId)) {
            List<WorkflowColumn> result = new ArrayList<>(4);

            for (ColumnDefinition def : DEFAULT_COLUMNS) {
                WorkflowColumn column = ensureSingleColumnWithinLock(projectId, def);
                result.add(column);
            }

            return result;
        }
    }

    /**
     * Dam bao mot cot duy nhat ton tai (goi trong khoi duoc dong bo boi synchronized).
     * Neu cot da ton tai, lay tra ve. Neu chua, tao moi.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    private WorkflowColumn ensureSingleColumnWithinLock(String projectId, ColumnDefinition def) {
        return workflowColumnRepository.findByProjectIdAndCode(projectId, def.code)
                .orElseGet(() -> {
                    WorkflowColumn column = new WorkflowColumn(
                            UUID.randomUUID().toString(),
                            projectId,
                            def.code,
                            def.name,
                            def.position,
                            def.isDone
                    );
                    return workflowColumnRepository.saveAndFlush(column);
                });
    }

    private record ColumnDefinition(String code, String name, Integer position, Boolean isDone) {
    }
}