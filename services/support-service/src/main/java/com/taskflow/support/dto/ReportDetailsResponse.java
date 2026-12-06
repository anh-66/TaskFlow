package com.taskflow.support.dto;

import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ReportDetailsResponse(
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
        List<ReportCommentResponse> comments) {

    public static ReportDetailsResponse from(Report report, List<ReportCommentResponse> comments) {
        return new ReportDetailsResponse(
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
                List.copyOf(comments));
    }
}
