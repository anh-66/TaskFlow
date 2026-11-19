package com.taskflow.task.repository;

import com.taskflow.task.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * Truy cap bang tasks. Chi quyet trong task_db (database per service).
 */
@Repository
public interface TaskRepository extends JpaRepository<Task, String> {

    Optional<Task> findById(String id);
}