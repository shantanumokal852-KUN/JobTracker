package com.jobtracker.dto.goal;

import com.jobtracker.entity.enums.GoalPeriodType;

import java.time.Instant;
import java.time.LocalDate;

public record GoalResponse(
        Long id,
        GoalPeriodType periodType,
        Integer targetCount,
        long completedCount,
        double progressPercentage,
        boolean achieved,
        LocalDate startDate,
        LocalDate endDate,
        String title,
        Instant createdAt,
        Instant updatedAt
) {
}
