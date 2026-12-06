package com.taskflow.support.dto;

import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record AdminReportDetailsResponse(
        UUID id,
        UUID reporterUserId,
        ReportType type,
        String title,
        String description,
        String pageUrl,
        UUID organizationId,
        UUID projectId,
        ReportStatus status,
        UUID assignedAdminId,
        String resolutionNote,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime resolvedAt,
        List<ReportCommentResponse> comments,
        List<ReportEventResponse> events) {

    public static AdminReportDetailsResponse from(
            com.taskflow.support.entity.Report report,
            List<ReportCommentResponse> comments,
            List<ReportEventResponse> events) {
        return new AdminReportDetailsResponse(
                report.getId(),
                report.getReporterUserId(),
                report.getType(),
                report.getTitle(),
                report.getDescription(),
                report.getPageUrl(),
                report.getOrganizationId(),
                report.getProjectId(),
                report.getStatus(),
                report.getAssignedAdminId(),
                report.getResolutionNote(),
                report.getCreatedAt(),
                report.getUpdatedAt(),
                report.getResolvedAt(),
                List.copyOf(comments),
                List.copyOf(events));
    }
}
