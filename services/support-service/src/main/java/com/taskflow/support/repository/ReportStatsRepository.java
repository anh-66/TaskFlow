package com.taskflow.support.repository;

import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

@Repository
public class ReportStatsRepository {
    private final JdbcTemplate jdbcTemplate;

    public ReportStatsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public AggregateStats aggregate() {
        AggregateStats counts = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) AS total,
                       SUM(status = 'OPEN') AS open_count,
                       SUM(status = 'IN_PROGRESS') AS in_progress_count,
                       SUM(status = 'RESOLVED') AS resolved_count,
                       SUM(status = 'REJECTED') AS rejected_count,
                       SUM(status = 'OPEN' AND created_at < UTC_TIMESTAMP(6) - INTERVAL 7 DAY)
                           AS open_older_than_7_days,
                       AVG(CASE WHEN status = 'RESOLVED'
                                     AND resolved_at >= UTC_TIMESTAMP(6) - INTERVAL 30 DAY
                                THEN TIMESTAMPDIFF(MICROSECOND, created_at, resolved_at) / 3600000000.0
                           END) AS avg_resolution_hours,
                       SUM(created_at >= UTC_TIMESTAMP(6) - INTERVAL 7 DAY) AS new_last_7_days
                FROM reports
                """, (resultSet, rowNumber) -> new AggregateStats(
                resultSet.getLong("total"),
                resultSet.getLong("open_count"),
                resultSet.getLong("in_progress_count"),
                resultSet.getLong("resolved_count"),
                resultSet.getLong("rejected_count"),
                resultSet.getLong("open_older_than_7_days"),
                resultSet.getBigDecimal("avg_resolution_hours"),
                resultSet.getLong("new_last_7_days")));

        EnumMap<ReportStatus, Long> byStatus = new EnumMap<>(ReportStatus.class);
        for (ReportStatus status : ReportStatus.values()) {
            byStatus.put(status, 0L);
        }
        byStatus.put(ReportStatus.OPEN, counts.openCount());
        byStatus.put(ReportStatus.IN_PROGRESS, counts.inProgressCount());
        byStatus.put(ReportStatus.RESOLVED, counts.resolvedCount());
        byStatus.put(ReportStatus.REJECTED, counts.rejectedCount());

        EnumMap<ReportType, Long> byType = new EnumMap<>(ReportType.class);
        for (ReportType type : ReportType.values()) {
            byType.put(type, 0L);
        }
        jdbcTemplate.query(
                "SELECT type, COUNT(*) AS report_count FROM reports GROUP BY type",
                resultSet -> {
                    byType.put(
                            ReportType.valueOf(resultSet.getString("type")),
                            resultSet.getLong("report_count"));
                });

        BigDecimal average = counts.averageResolutionHours();
        return new AggregateStats(
                counts.total(),
                counts.openCount(),
                counts.inProgressCount(),
                counts.resolvedCount(),
                counts.rejectedCount(),
                counts.openOlderThan7Days(),
                average,
                counts.newLast7Days(),
                byStatus,
                byType);
    }

    public record AggregateStats(
            long total,
            long openCount,
            long inProgressCount,
            long resolvedCount,
            long rejectedCount,
            long openOlderThan7Days,
            BigDecimal averageResolutionHours,
            long newLast7Days,
            Map<ReportStatus, Long> byStatus,
            Map<ReportType, Long> byType) {

        private AggregateStats(
                long total,
                long openCount,
                long inProgressCount,
                long resolvedCount,
                long rejectedCount,
                long openOlderThan7Days,
                BigDecimal averageResolutionHours,
                long newLast7Days) {
            this(total, openCount, inProgressCount, resolvedCount, rejectedCount,
                    openOlderThan7Days, averageResolutionHours, newLast7Days, Map.of(), Map.of());
        }
    }
}
