package com.taskflow.auth.service;

import com.taskflow.auth.repository.AdminUserStatsRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminUserStatsServiceTest {
    @Test
    void fillsMissingSignupDaysAndReturnsAggregateValues() {
        AdminUserStatsRepository repository = mock(AdminUserStatsRepository.class);
        ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
        Clock clock = Clock.fixed(Instant.parse("2026-03-03T02:00:00Z"), ZoneOffset.UTC);
        LocalDate today = LocalDate.now(clock.withZone(zone));
        when(repository.aggregate(
                today.atStartOfDay(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime(),
                today.minusDays(6).atStartOfDay(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime(),
                today.minusDays(29).atStartOfDay(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime(),
                today.minusDays(6).atStartOfDay(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime()))
                .thenReturn(new AdminUserStatsRepository.AggregateCounts(9, 7, 1, 1, 2, 4, 8, 3));
        when(repository.signupsPerDay(today.minusDays(2), today, zone))
                .thenReturn(Map.of(today.minusDays(2), 1L, today, 2L));

        var response = new AdminUserStatsService(repository, clock, zone.getId()).get(3);

        assertEquals(9, response.total());
        assertEquals(7, response.active());
        assertEquals(3, response.activeLast7d());
        assertEquals(3, response.signupsPerDay().size());
        assertEquals(0, response.signupsPerDay().get(1).count());
    }

    @Test
    void rejectsDaysOutsideTheSupportedRange() {
        AdminUserStatsService service = new AdminUserStatsService(
                mock(AdminUserStatsRepository.class), Clock.systemUTC(), "Asia/Ho_Chi_Minh");
        assertThrows(IllegalArgumentException.class, () -> service.get(0));
        assertThrows(IllegalArgumentException.class, () -> service.get(366));
    }
}
