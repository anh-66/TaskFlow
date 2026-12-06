package com.taskflow.support.repository;

import com.taskflow.support.entity.ReportEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReportEventRepository extends JpaRepository<ReportEvent, UUID> {
    List<ReportEvent> findByReport_IdOrderByCreatedAtAsc(UUID reportId);
}
