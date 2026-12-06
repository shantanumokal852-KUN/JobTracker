package com.jobtracker.mapper;

import com.jobtracker.dto.followup.FollowUpResponse;
import com.jobtracker.entity.FollowUp;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Component
public class FollowUpMapper {

    public FollowUpResponse toResponse(FollowUp entity, LocalDate today) {
        boolean overdue = !entity.isCompleted() && entity.getFollowUpDate().isBefore(today);

        return new FollowUpResponse(
                entity.getId(),
                entity.getApplication().getId(),
                entity.getApplication().getCompanyName(),
                entity.getApplication().getJobTitle(),
                entity.getFollowUpDate(),
                entity.getNotes(),
                entity.isCompleted(),
                overdue,
                entity.getCompletedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    public String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
