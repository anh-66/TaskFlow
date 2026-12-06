package com.taskflow.support.dto;

import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;

import java.util.Map;

public record ReportStatsResponse(
        long total,
        Map<ReportStatus, Long> byStatus,
        Map<ReportType, Long> byType,
        long openOlderThan7Days,
        double avgResolutionHours,
        long newLast7Days) {
}
