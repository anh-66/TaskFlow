package com.taskflow.support.repository;

import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.Optional;

public interface ReportRepository extends JpaRepository<Report, UUID>, JpaSpecificationExecutor<Report> {
    Page<Report> findByReporterUserIdOrderByCreatedAtDesc(UUID reporterUserId, Pageable pageable);

    Page<Report> findByReporterUserIdAndStatusOrderByCreatedAtDesc(
            UUID reporterUserId, ReportStatus status, Pageable pageable);

    Optional<Report> findByIdAndReporterUserId(UUID id, UUID reporterUserId);

    long countByReporterUserIdAndCreatedAtGreaterThanEqual(UUID reporterUserId, LocalDateTime since);

    long countByStatus(ReportStatus status);

    long countByType(ReportType type);
}
