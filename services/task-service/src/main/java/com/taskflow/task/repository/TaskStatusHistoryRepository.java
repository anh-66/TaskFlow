package com.taskflow.task.repository;

import com.taskflow.task.entity.TaskStatusHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskStatusHistoryRepository extends JpaRepository<TaskStatusHistory, String> {

    Page<TaskStatusHistory> findByProjectIdOrderByChangedAtDesc(String projectId, Pageable pageable);
}
