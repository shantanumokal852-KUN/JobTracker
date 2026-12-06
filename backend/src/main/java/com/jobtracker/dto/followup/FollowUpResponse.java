package com.jobtracker.dto.followup;

import java.time.Instant;
import java.time.LocalDate;

public record FollowUpResponse(
        Long id,
        Long applicationId,
        String companyName,
        String jobTitle,
        LocalDate followUpDate,
        String notes,
        boolean completed,
        boolean overdue,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
