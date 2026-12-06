package com.jobtracker.mapper;

import com.jobtracker.dto.application.ApplicationRequest;
import com.jobtracker.dto.application.ApplicationResponse;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.enums.ApplicationStatus;
import org.springframework.stereotype.Component;

@Component
public class ApplicationMapper {

    public void applyRequest(ApplicationRequest request, JobApplication entity) {
        entity.setCompanyName(request.companyName().trim());
        entity.setJobTitle(request.jobTitle().trim());
        entity.setJobDescription(trimToNull(request.jobDescription()));
        entity.setLocation(trimToNull(request.location()));
        entity.setJobType(request.jobType());
        entity.setWorkMode(request.workMode());
        entity.setSalaryRange(trimToNull(request.salaryRange()));
        entity.setJobUrl(trimToNull(request.jobUrl()));
        entity.setApplicationDate(request.applicationDate());
        if (request.status() != null) {
            entity.setStatus(request.status());
        } else if (entity.getStatus() == null) {
            entity.setStatus(ApplicationStatus.APPLIED);
        }
        entity.setSource(trimToNull(request.source()));
        entity.setNotes(trimToNull(request.notes()));
    }

    public ApplicationResponse toResponse(JobApplication entity) {
        return new ApplicationResponse(
                entity.getId(),
                entity.getCompanyName(),
                entity.getJobTitle(),
                entity.getJobDescription(),
                entity.getLocation(),
                entity.getJobType(),
                entity.getWorkMode(),
                entity.getSalaryRange(),
                entity.getJobUrl(),
                entity.getApplicationDate(),
                entity.getStatus(),
                entity.getSource(),
                entity.getNotes(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
