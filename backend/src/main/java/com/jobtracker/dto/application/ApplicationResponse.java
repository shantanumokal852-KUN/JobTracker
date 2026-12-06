package com.jobtracker.dto.application;

import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.JobType;
import com.jobtracker.entity.enums.WorkMode;

import java.time.Instant;
import java.time.LocalDate;

public record ApplicationResponse(
        Long id,
        String companyName,
        String jobTitle,
        String jobDescription,
        String location,
        JobType jobType,
        WorkMode workMode,
        String salaryRange,
        String jobUrl,
        LocalDate applicationDate,
        ApplicationStatus status,
        String source,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {
}
