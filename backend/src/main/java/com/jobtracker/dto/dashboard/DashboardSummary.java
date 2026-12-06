package com.jobtracker.dto.dashboard;

public record DashboardSummary(
        long totalApplications,
        long appliedCount,
        long interviewsCount,
        long offersCount,
        long rejectionsCount
) {
}
