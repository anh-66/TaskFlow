package com.taskflow.support.service;

import com.taskflow.support.dto.ReportStatsResponse;
import com.taskflow.support.repository.ReportStatsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class ReportStatsService {
    private final ReportStatsRepository reportStatsRepository;

    public ReportStatsService(ReportStatsRepository reportStatsRepository) {
        this.reportStatsRepository = reportStatsRepository;
    }

    @Transactional(readOnly = true)
    public ReportStatsResponse getStats() {
        ReportStatsRepository.AggregateStats stats = reportStatsRepository.aggregate();
        return new ReportStatsResponse(
                stats.total(),
                stats.byStatus(),
                stats.byType(),
                stats.openOlderThan7Days(),
                stats.averageResolutionHours() == null
                        ? 0.0
                        : stats.averageResolutionHours().doubleValue(),
                stats.newLast7Days());
    }
}
