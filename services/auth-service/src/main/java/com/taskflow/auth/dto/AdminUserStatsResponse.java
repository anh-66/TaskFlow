package com.taskflow.auth.dto;

import java.time.LocalDate;
import java.util.List;

public record AdminUserStatsResponse(
        long total,
        long active,
        long locked,
        long admins,
        long newToday,
        long new7d,
        long new30d,
        long activeLast7d,
        List<SignupPerDay> signupsPerDay) {

    public record SignupPerDay(LocalDate date, long count) {
    }
}
