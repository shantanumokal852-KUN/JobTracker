package com.jobtracker.dto.analytics;

public record CategoryCountItem(
        String name,
        long count,
        double percentage
) {
}
