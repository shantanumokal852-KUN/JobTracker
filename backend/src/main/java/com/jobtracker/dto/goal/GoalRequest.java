package com.jobtracker.dto.goal;

import com.jobtracker.entity.enums.GoalPeriodType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record GoalRequest(
        @NotNull(message = "Period type is required")
        GoalPeriodType periodType,

        @NotNull(message = "Target count is required")
        @Min(value = 1, message = "Target count must be at least 1")
        @Max(value = 1000, message = "Target count must not exceed 1000")
        Integer targetCount,

        @NotNull(message = "Start date is required")
        LocalDate startDate,

        LocalDate endDate,

        @Size(max = 150, message = "Title must not exceed 150 characters")
        String title
) {
}
