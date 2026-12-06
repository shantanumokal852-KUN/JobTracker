package com.jobtracker.dto.application;

import com.jobtracker.entity.enums.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record ApplicationStatusUpdateRequest(
        @NotNull(message = "Status is required")
        ApplicationStatus status
) {
}
