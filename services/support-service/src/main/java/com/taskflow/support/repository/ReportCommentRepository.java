package com.taskflow.support.repository;

import com.taskflow.support.entity.ReportComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ReportCommentRepository extends JpaRepository<ReportComment, UUID> {
    List<ReportComment> findByReport_IdAndInternalFalseOrderByCreatedAtAsc(UUID reportId);

    List<ReportComment> findByReport_IdOrderByCreatedAtAsc(UUID reportId);
}
