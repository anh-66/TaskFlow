package com.taskflow.support.controller;

import com.taskflow.support.dto.ReportStatsResponse;
import com.taskflow.support.service.ReportStatsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/stats/reports")
@Tag(name = "Admin", description = "Support report administration")
public class AdminReportStatsController {
    private final ReportStatsService reportStatsService;

    public AdminReportStatsController(ReportStatsService reportStatsService) {
        this.reportStatsService = reportStatsService;
    }

    @GetMapping
    public ReportStatsResponse getStats() {
        return reportStatsService.getStats();
    }
}
