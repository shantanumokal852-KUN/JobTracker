package com.jobtracker.mapper;

import com.jobtracker.dto.interview.InterviewRequest;
import com.jobtracker.dto.interview.InterviewResponse;
import com.jobtracker.entity.Interview;
import com.jobtracker.entity.enums.InterviewOutcome;
import org.springframework.stereotype.Component;

@Component
public class InterviewMapper {

    public void applyRequest(InterviewRequest request, Interview entity) {
        entity.setInterviewDate(request.interviewDate());
        entity.setInterviewType(request.interviewType());
        entity.setInterviewRound(request.interviewRound());
        entity.setInterviewerName(trimToNull(request.interviewerName()));
        entity.setMeetingLink(trimToNull(request.meetingLink()));
        entity.setNotes(trimToNull(request.notes()));
        if (request.outcome() != null) {
            entity.setOutcome(request.outcome());
        } else if (entity.getOutcome() == null) {
            entity.setOutcome(InterviewOutcome.PENDING);
        }
    }

    public InterviewResponse toResponse(Interview entity) {
        return new InterviewResponse(
                entity.getId(),
                entity.getApplication().getId(),
                entity.getApplication().getCompanyName(),
                entity.getApplication().getJobTitle(),
                entity.getInterviewDate(),
                entity.getInterviewType(),
                entity.getInterviewRound(),
                entity.getInterviewerName(),
                entity.getMeetingLink(),
                entity.getNotes(),
                entity.getOutcome(),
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
