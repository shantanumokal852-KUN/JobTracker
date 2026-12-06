package com.jobtracker.dto.analytics;

public record MonthlyTrendItem(
        String month,
        String label,
        long count
) {
}
