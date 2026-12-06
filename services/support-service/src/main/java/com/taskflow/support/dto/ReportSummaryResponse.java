package com.taskflow.support.dto;

import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReportSummaryResponse(UUID id, ReportStatus status, LocalDateTime createdAt) {
    public static ReportSummaryResponse from(Report report) {
        return new ReportSummaryResponse(report.getId(), report.getStatus(), report.getCreatedAt());
    }
}
