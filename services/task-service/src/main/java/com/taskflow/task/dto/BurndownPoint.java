package com.taskflow.task.dto;

import java.time.LocalDate;

public record BurndownPoint(LocalDate date, long remainingTasks) {
}
