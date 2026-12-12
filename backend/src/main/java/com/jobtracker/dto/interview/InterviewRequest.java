package com.jobtracker.dto.interview;

import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.entity.enums.InterviewType;
import com.jobtracker.validation.SafeHttpUrl;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record InterviewRequest(
        @NotNull(message = "Application is required")
        Long applicationId,

        @NotNull(message = "Interview date and time is required")
        Instant interviewDate,

        @NotNull(message = "Interview type is required")
        InterviewType interviewType,

        @NotNull(message = "Interview round is required")
        @Min(value = 1, message = "Interview round must be at least 1")
        @Max(value = 20, message = "Interview round must not exceed 20")
        Integer interviewRound,

        @Size(max = 150, message = "Interviewer name must not exceed 150 characters")
        String interviewerName,

        @Size(max = 500, message = "Meeting link must not exceed 500 characters")
        @SafeHttpUrl(message = "Meeting link must be a valid HTTP or HTTPS URL")
        String meetingLink,

        String notes,

        InterviewOutcome outcome
) {
}
