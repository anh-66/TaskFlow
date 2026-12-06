package com.taskflow.support.dto;

import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminReportListResponse(
        UUID id,
        UUID reporterUserId,
        ReportType type,
        String title,
        ReportStatus status,
        UUID assignedAdminId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {

    public static AdminReportListResponse from(Report report) {
        return new AdminReportListResponse(
                report.getId(),
                report.getReporterUserId(),
                report.getType(),
                report.getTitle(),
                report.getStatus(),
                report.getAssignedAdminId(),
                report.getCreatedAt(),
                report.getUpdatedAt());
    }
}
