package com.taskflow.auth.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class AdminUserStatsRepository {
    private final JdbcTemplate jdbcTemplate;

    public AdminUserStatsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public AggregateCounts aggregate(
            LocalDateTime todayStartUtc,
            LocalDateTime sevenDayStartUtc,
            LocalDateTime thirtyDayStartUtc,
            LocalDateTime lastLoginStartUtc) {
        Map<String, Object> row = jdbcTemplate.queryForMap("""
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN status = 'ACTIVE' THEN 1 ELSE 0 END) AS active,
                       SUM(CASE WHEN status = 'LOCKED' THEN 1 ELSE 0 END) AS locked,
                       SUM(CASE WHEN platform_role = 'SYSTEM_ADMIN' THEN 1 ELSE 0 END) AS admins,
                       SUM(CASE WHEN created_at >= ? THEN 1 ELSE 0 END) AS new_today,
                       SUM(CASE WHEN created_at >= ? THEN 1 ELSE 0 END) AS new_7d,
                       SUM(CASE WHEN created_at >= ? THEN 1 ELSE 0 END) AS new_30d,
                       SUM(CASE WHEN status = 'ACTIVE' AND last_login_at >= ? THEN 1 ELSE 0 END) AS active_last_7d
                FROM users
                """, todayStartUtc, sevenDayStartUtc, thirtyDayStartUtc, lastLoginStartUtc);
        return new AggregateCounts(
                number(row, "total"), number(row, "active"), number(row, "locked"),
                number(row, "admins"), number(row, "new_today"), number(row, "new_7d"),
                number(row, "new_30d"), number(row, "active_last_7d"));
    }

    public Map<LocalDate, Long> signupsPerDay(LocalDate firstDay, LocalDate lastDay, ZoneId zoneId) {
        List<Object> parameters = new ArrayList<>();
        StringBuilder dayCase = new StringBuilder("CASE ");
        for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
            LocalDateTime fromUtc = day.atStartOfDay(zoneId).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
            LocalDateTime toUtc = day.plusDays(1).atStartOfDay(zoneId)
                    .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
            dayCase.append("WHEN created_at >= ? AND created_at < ? THEN ? ");
            parameters.add(fromUtc);
            parameters.add(toUtc);
            parameters.add(Date.valueOf(day));
        }
        LocalDateTime firstUtc = firstDay.atStartOfDay(zoneId).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        LocalDateTime afterLastUtc = lastDay.plusDays(1).atStartOfDay(zoneId)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        dayCase.append("ELSE NULL END");
        parameters.add(firstUtc);
        parameters.add(afterLastUtc);

        String sql = "SELECT " + dayCase + " AS signup_day, COUNT(*) AS signup_count "
                + "FROM users WHERE created_at >= ? AND created_at < ? GROUP BY signup_day";
        List<DailySignup> rows = jdbcTemplate.query(sql, (resultSet, rowNum) -> {
            Date date = resultSet.getDate("signup_day");
            return new DailySignup(date.toLocalDate(), resultSet.getLong("signup_count"));
        }, parameters.toArray());
        Map<LocalDate, Long> counts = new HashMap<>();
        rows.forEach(row -> counts.put(row.date(), row.count()));
        return counts;
    }

    private long number(Map<String, Object> row, String name) {
        Number value = (Number) row.get(name);
        return value == null ? 0 : value.longValue();
    }

    public record AggregateCounts(
            long total,
            long active,
            long locked,
            long admins,
            long newToday,
            long new7d,
            long new30d,
            long activeLast7d) {
    }

    public record DailySignup(LocalDate date, long count) {
    }
}
