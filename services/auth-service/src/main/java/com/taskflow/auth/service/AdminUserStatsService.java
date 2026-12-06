package com.taskflow.auth.service;

import com.taskflow.auth.dto.AdminUserStatsResponse;
import com.taskflow.auth.repository.AdminUserStatsRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Service
public class AdminUserStatsService {
    private final AdminUserStatsRepository statsRepository;
    private final Clock clock;
    private final ZoneId timeZone;

    public AdminUserStatsService(
            AdminUserStatsRepository statsRepository,
            Clock clock,
            @Value("${taskflow.admin.statistics-time-zone:Asia/Ho_Chi_Minh}") String timeZone) {
        this.statsRepository = statsRepository;
        this.clock = clock;
        this.timeZone = ZoneId.of(timeZone);
    }

    @Transactional(readOnly = true)
    public AdminUserStatsResponse get(int days) {
        if (days < 1 || days > 365) {
            throw new IllegalArgumentException("days must be between 1 and 365");
        }
        LocalDate today = LocalDate.now(clock.withZone(timeZone));
        LocalDateTime todayStartUtc = startUtc(today);
        LocalDateTime sevenDayStartUtc = startUtc(today.minusDays(6));
        LocalDateTime thirtyDayStartUtc = startUtc(today.minusDays(29));
        LocalDateTime lastLoginStartUtc = startUtc(today.minusDays(6));
        var counts = statsRepository.aggregate(
                todayStartUtc, sevenDayStartUtc, thirtyDayStartUtc, lastLoginStartUtc);

        LocalDate firstDay = today.minusDays(days - 1L);
        var dailyCounts = statsRepository.signupsPerDay(firstDay, today, timeZone);
        List<AdminUserStatsResponse.SignupPerDay> daily = new ArrayList<>(days);
        for (LocalDate date = firstDay; !date.isAfter(today); date = date.plusDays(1)) {
            daily.add(new AdminUserStatsResponse.SignupPerDay(date, dailyCounts.getOrDefault(date, 0L)));
        }
        return new AdminUserStatsResponse(counts.total(), counts.active(), counts.locked(),
                counts.admins(), counts.newToday(), counts.new7d(), counts.new30d(),
                counts.activeLast7d(), List.copyOf(daily));
    }

    private LocalDateTime startUtc(LocalDate date) {
        return date.atStartOfDay(timeZone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }
}
