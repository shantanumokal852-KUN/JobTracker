package com.jobtracker.service;

import com.jobtracker.dto.interview.InterviewOutcomeUpdateRequest;
import com.jobtracker.dto.interview.InterviewRequest;
import com.jobtracker.dto.interview.InterviewResponse;
import com.jobtracker.entity.Interview;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.exception.ResourceNotFoundException;
import com.jobtracker.mapper.InterviewMapper;
import com.jobtracker.repository.InterviewRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class InterviewService {

    private final InterviewRepository interviewRepository;
    private final JobApplicationService jobApplicationService;
    private final ActivityLogService activityLogService;
    private final InterviewMapper interviewMapper;
    private final Clock clock;

    public InterviewService(
            InterviewRepository interviewRepository,
            JobApplicationService jobApplicationService,
            ActivityLogService activityLogService,
            InterviewMapper interviewMapper
    ) {
        this(interviewRepository, jobApplicationService, activityLogService, interviewMapper, Clock.systemUTC());
    }

    @Autowired
    public InterviewService(
            InterviewRepository interviewRepository,
            JobApplicationService jobApplicationService,
            ActivityLogService activityLogService,
            InterviewMapper interviewMapper,
            Clock clock
    ) {
        this.interviewRepository = interviewRepository;
        this.jobApplicationService = jobApplicationService;
        this.activityLogService = activityLogService;
        this.interviewMapper = interviewMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> listInterviews(Long userId, String filter, Long applicationId) {
        if (applicationId != null) {
            jobApplicationService.findOwnedApplication(userId, applicationId);
            return interviewRepository.findByApplicationIdAndUserId(applicationId, userId)
                    .stream()
                    .map(interviewMapper::toResponse)
                    .toList();
        }

        String normalizedFilter = filter == null || filter.isBlank()
                ? "all"
                : filter.trim().toLowerCase(Locale.ROOT);

        Instant now = Instant.now(clock);
        List<Interview> results = switch (normalizedFilter) {
            case "all" -> interviewRepository.findAllByUserId(userId);
            case "upcoming" -> interviewRepository.findUpcomingByUserId(userId, now, InterviewOutcome.PENDING);
            case "completed" -> interviewRepository.findCompletedOrPastByUserId(userId, now, InterviewOutcome.PENDING);
            default -> throw new BadRequestException("Invalid filter. Allowed values: all, upcoming, completed");
        };

        return results.stream().map(interviewMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public InterviewResponse getInterview(Long userId, Long interviewId) {
        Interview interview = findOwnedInterview(userId, interviewId);
        return interviewMapper.toResponse(interview);
    }

    @Transactional
    public InterviewResponse createInterview(Long userId, InterviewRequest request) {
        JobApplication application = jobApplicationService.findOwnedApplication(userId, request.applicationId());

        Interview entity = new Interview();
        entity.setApplication(application);
        interviewMapper.applyRequest(request, entity);

        Interview saved = interviewRepository.save(entity);
        activityLogService.record(
                application.getUser(),
                application,
                ActivityActionType.INTERVIEW_SCHEDULED,
                "INTERVIEW",
                saved.getId(),
                "Scheduled Round " + saved.getInterviewRound() + " " + saved.getInterviewType()
                        + " interview for " + application.getJobTitle() + " at " + application.getCompanyName()
        );
        return interviewMapper.toResponse(saved);
    }

    @Transactional
    public InterviewResponse updateInterview(Long userId, Long interviewId, InterviewRequest request) {
        Interview existing = findOwnedInterview(userId, interviewId);
        InterviewOutcome previousOutcome = existing.getOutcome();

        JobApplication targetApplication = existing.getApplication();
        if (!targetApplication.getId().equals(request.applicationId())) {
            targetApplication = jobApplicationService.findOwnedApplication(userId, request.applicationId());
            existing.setApplication(targetApplication);
        }

        interviewMapper.applyRequest(request, existing);
        Interview saved = interviewRepository.save(existing);

        ActivityActionType action = resolveUpdateAction(previousOutcome, saved.getOutcome());
        String detail = action == ActivityActionType.INTERVIEW_COMPLETED
                ? "Recorded interview outcome (" + saved.getOutcome() + ") for "
                        + targetApplication.getJobTitle() + " at " + targetApplication.getCompanyName()
                : "Updated Round " + saved.getInterviewRound() + " interview for "
                        + targetApplication.getJobTitle() + " at " + targetApplication.getCompanyName();

        activityLogService.record(
                targetApplication.getUser(),
                targetApplication,
                action,
                "INTERVIEW",
                saved.getId(),
                detail
        );
        return interviewMapper.toResponse(saved);
    }

    @Transactional
    public InterviewResponse updateOutcome(Long userId, Long interviewId, InterviewOutcomeUpdateRequest request) {
        Interview existing = findOwnedInterview(userId, interviewId);
        InterviewOutcome previousOutcome = existing.getOutcome();

        existing.setOutcome(request.outcome());
        if (request.notes() != null) {
            existing.setNotes(interviewMapper.trimToNull(request.notes()));
        }

        Interview saved = interviewRepository.save(existing);
        JobApplication application = saved.getApplication();

        ActivityActionType action = resolveUpdateAction(previousOutcome, saved.getOutcome());
        String detail = "Updated interview outcome to " + saved.getOutcome()
                + " for " + application.getJobTitle() + " at " + application.getCompanyName();

        activityLogService.record(
                application.getUser(),
                application,
                action,
                "INTERVIEW",
                saved.getId(),
                detail
        );
        return interviewMapper.toResponse(saved);
    }

    @Transactional
    public void deleteInterview(Long userId, Long interviewId) {
        Interview existing = findOwnedInterview(userId, interviewId);
        JobApplication application = existing.getApplication();
        User owner = application.getUser();
        String summary = "Deleted Round " + existing.getInterviewRound() + " interview for "
                + application.getJobTitle() + " at " + application.getCompanyName();

        interviewRepository.delete(existing);
        activityLogService.record(
                owner,
                application,
                ActivityActionType.INTERVIEW_DELETED,
                "INTERVIEW",
                interviewId,
                summary
        );
    }

    private Interview findOwnedInterview(Long userId, Long interviewId) {
        return interviewRepository.findByIdAndUserId(interviewId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));
    }

    private ActivityActionType resolveUpdateAction(InterviewOutcome previousOutcome, InterviewOutcome nextOutcome) {
        if (previousOutcome == InterviewOutcome.PENDING
                && nextOutcome != InterviewOutcome.PENDING
                && nextOutcome != InterviewOutcome.RESCHEDULED) {
            return ActivityActionType.INTERVIEW_COMPLETED;
        }
        return ActivityActionType.INTERVIEW_UPDATED;
    }
}
