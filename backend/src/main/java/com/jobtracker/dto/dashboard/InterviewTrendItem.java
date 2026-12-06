package com.jobtracker.dto.dashboard;

public record InterviewTrendItem(
        String month,
        String label,
        long total,
        long passed,
        long failed,
        long pending
) {
}
