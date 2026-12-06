package com.jobtracker.dto.followup;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record FollowUpRequest(
        @NotNull(message = "Application is required")
        Long applicationId,

        @NotNull(message = "Follow-up date is required")
        LocalDate followUpDate,

        String notes
) {
}
