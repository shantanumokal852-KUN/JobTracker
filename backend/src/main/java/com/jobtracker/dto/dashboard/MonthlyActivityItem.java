package com.jobtracker.dto.dashboard;

public record MonthlyActivityItem(
        String month,
        String label,
        long applicationsCount,
        long interviewsCount
) {
}
