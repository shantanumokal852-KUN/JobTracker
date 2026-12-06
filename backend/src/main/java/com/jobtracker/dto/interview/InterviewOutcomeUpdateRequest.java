package com.jobtracker.dto.interview;

import com.jobtracker.entity.enums.InterviewOutcome;
import jakarta.validation.constraints.NotNull;

public record InterviewOutcomeUpdateRequest(
        @NotNull(message = "Outcome is required")
        InterviewOutcome outcome,

        String notes
) {
}
