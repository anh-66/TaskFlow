package com.taskflow.task.dto;

import java.time.LocalDate;

public record ThroughputPoint(LocalDate weekStart, long completedTasks) {
}
