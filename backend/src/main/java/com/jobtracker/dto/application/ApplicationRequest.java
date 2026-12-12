package com.jobtracker.dto.application;

import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.JobType;
import com.jobtracker.entity.enums.WorkMode;
import com.jobtracker.validation.SafeHttpUrl;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record ApplicationRequest(
        @NotBlank(message = "Company name is required")
        @Size(max = 150, message = "Company name must not exceed 150 characters")
        String companyName,

        @NotBlank(message = "Job title is required")
        @Size(max = 150, message = "Job title must not exceed 150 characters")
        String jobTitle,

        String jobDescription,

        @Size(max = 150, message = "Location must not exceed 150 characters")
        String location,

        JobType jobType,

        WorkMode workMode,

        @Size(max = 100, message = "Salary range must not exceed 100 characters")
        String salaryRange,

        @Size(max = 500, message = "Job URL must not exceed 500 characters")
        @SafeHttpUrl(message = "Job URL must be a valid HTTP or HTTPS URL")
        String jobUrl,

        @NotNull(message = "Application date is required")
        LocalDate applicationDate,

        ApplicationStatus status,

        @Size(max = 100, message = "Source must not exceed 100 characters")
        String source,

        String notes
) {
}
