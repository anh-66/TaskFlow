package com.taskflow.support.service;

import com.taskflow.support.dto.ReportStatsResponse;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;
import com.taskflow.support.repository.ReportStatsRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReportStatsServiceTest {
    @Test
    void mapsNullAggregatesToZeroAndIncludesAllBuckets() {
        ReportStatsRepository repository = mock(ReportStatsRepository.class);
        when(repository.aggregate()).thenReturn(new ReportStatsRepository.AggregateStats(
                0, 0, 0, 0, 0, 0, null, 0,
                Map.of(
                        ReportStatus.OPEN, 0L,
                        ReportStatus.IN_PROGRESS, 0L,
                        ReportStatus.RESOLVED, 0L,
                        ReportStatus.REJECTED, 0L),
                Map.of(
                        ReportType.BUG, 0L,
                        ReportType.FEEDBACK, 0L,
                        ReportType.ABUSE, 0L,
                        ReportType.OTHER, 0L)));

        ReportStatsResponse stats = new ReportStatsService(repository).getStats();

        assertThat(stats.total()).isZero();
        assertThat(stats.avgResolutionHours()).isZero();
        assertThat(stats.byStatus()).hasSize(4);
        assertThat(stats.byType()).hasSize(4);
    }

    @Test
    void preservesComputedAggregateValues() {
        ReportStatsRepository repository = mock(ReportStatsRepository.class);
        when(repository.aggregate()).thenReturn(new ReportStatsRepository.AggregateStats(
                3, 1, 0, 1, 1, 1, BigDecimal.valueOf(4.5), 2,
                Map.of(ReportStatus.OPEN, 1L, ReportStatus.IN_PROGRESS, 0L,
                        ReportStatus.RESOLVED, 1L, ReportStatus.REJECTED, 1L),
                Map.of(ReportType.BUG, 2L, ReportType.FEEDBACK, 0L,
                        ReportType.ABUSE, 1L, ReportType.OTHER, 0L)));

        ReportStatsResponse stats = new ReportStatsService(repository).getStats();

        assertThat(stats.total()).isEqualTo(3);
        assertThat(stats.openOlderThan7Days()).isEqualTo(1);
        assertThat(stats.avgResolutionHours()).isEqualTo(4.5);
        assertThat(stats.newLast7Days()).isEqualTo(2);
    }
}
