package com.jobtracker.dto.dashboard;

import com.jobtracker.entity.enums.ApplicationStatus;

public record StatusCountItem(
        ApplicationStatus status,
        long count
) {
}
