package com.jobtracker.dto.followup;

import jakarta.validation.constraints.NotNull;

public record FollowUpCompleteRequest(
        @NotNull(message = "Completed flag is required")
        Boolean completed
) {
}
