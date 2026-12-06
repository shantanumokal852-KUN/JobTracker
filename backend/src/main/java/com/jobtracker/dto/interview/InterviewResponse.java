package com.jobtracker.dto.interview;

import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.entity.enums.InterviewType;

import java.time.Instant;

public record InterviewResponse(
        Long id,
        Long applicationId,
        String companyName,
        String jobTitle,
        Instant interviewDate,
        InterviewType interviewType,
        Integer interviewRound,
        String interviewerName,
        String meetingLink,
        String notes,
        InterviewOutcome outcome,
        Instant createdAt,
        Instant updatedAt
) {
}
