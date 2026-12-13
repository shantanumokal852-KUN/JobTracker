package com.jobtracker.service;

import com.jobtracker.dto.followup.FollowUpCompleteRequest;
import com.jobtracker.dto.followup.FollowUpRequest;
import com.jobtracker.dto.followup.FollowUpResponse;
import com.jobtracker.entity.FollowUp;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.exception.ResourceNotFoundException;
import com.jobtracker.mapper.FollowUpMapper;
import com.jobtracker.repository.FollowUpRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
public class FollowUpService {

    private final FollowUpRepository followUpRepository;
    private final JobApplicationService jobApplicationService;
    private final ActivityLogService activityLogService;
    private final FollowUpMapper followUpMapper;
    private final Clock clock;

    public FollowUpService(
            FollowUpRepository followUpRepository,
            JobApplicationService jobApplicationService,
            ActivityLogService activityLogService,
            FollowUpMapper followUpMapper
    ) {
        this(followUpRepository, jobApplicationService, activityLogService, followUpMapper, Clock.systemUTC());
    }

    @Autowired
    public FollowUpService(
            FollowUpRepository followUpRepository,
            JobApplicationService jobApplicationService,
            ActivityLogService activityLogService,
            FollowUpMapper followUpMapper,
            Clock clock
    ) {
        this.followUpRepository = followUpRepository;
        this.jobApplicationService = jobApplicationService;
        this.activityLogService = activityLogService;
        this.followUpMapper = followUpMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<FollowUpResponse> listFollowUps(Long userId, String filter, Long applicationId) {
        LocalDate today = LocalDate.now(clock);

        if (applicationId != null) {
            jobApplicationService.findOwnedApplication(userId, applicationId);
            return followUpRepository.findByApplicationIdAndUserId(applicationId, userId)
                    .stream()
                    .map(f -> followUpMapper.toResponse(f, today))
                    .toList();
        }

        String normalizedFilter = (filter == null || filter.isBlank())
                ? "all"
                : filter.trim().toLowerCase(Locale.ROOT);

        List<FollowUp> results = switch (normalizedFilter) {
            case "all" -> followUpRepository.findAllByUserId(userId);
            case "overdue" -> followUpRepository.findOverdueByUserId(userId, today);
            case "upcoming" -> followUpRepository.findUpcomingByUserId(userId, today);
            case "completed" -> followUpRepository.findCompletedByUserId(userId);
            default -> throw new BadRequestException(
                    "Invalid filter. Allowed values: all, overdue, upcoming, completed"
            );
        };

        return results.stream()
                .map(f -> followUpMapper.toResponse(f, today))
                .toList();
    }

    @Transactional(readOnly = true)
    public FollowUpResponse getFollowUp(Long userId, Long followUpId) {
        FollowUp followUp = findOwnedFollowUp(userId, followUpId);
        return followUpMapper.toResponse(followUp, LocalDate.now(clock));
    }

    @Transactional
    public FollowUpResponse createFollowUp(Long userId, FollowUpRequest request) {
        JobApplication application = jobApplicationService.findOwnedApplication(userId, request.applicationId());

        FollowUp entity = new FollowUp();
        entity.setUser(application.getUser());
        entity.setApplication(application);
        entity.setFollowUpDate(request.followUpDate());
        entity.setNotes(followUpMapper.trimToNull(request.notes()));
        entity.setCompleted(false);

        FollowUp saved = followUpRepository.save(entity);
        activityLogService.record(
                application.getUser(),
                application,
                ActivityActionType.FOLLOW_UP_CREATED,
                "FOLLOW_UP",
                saved.getId(),
                "Scheduled follow-up for " + application.getCompanyName() + " (" + application.getJobTitle()
                        + ") on " + saved.getFollowUpDate()
        );
        return followUpMapper.toResponse(saved, LocalDate.now(clock));
    }

    @Transactional
    public FollowUpResponse updateFollowUp(Long userId, Long followUpId, FollowUpRequest request) {
        FollowUp existing = findOwnedFollowUp(userId, followUpId);
        JobApplication targetApplication = existing.getApplication();
        boolean applicationChanged = !targetApplication.getId().equals(request.applicationId());

        if (applicationChanged) {
            targetApplication = jobApplicationService.findOwnedApplication(userId, request.applicationId());
            existing.setApplication(targetApplication);
        }

        String normalizedNotes = followUpMapper.trimToNull(request.notes());
        boolean changed = applicationChanged
                || !existing.getFollowUpDate().equals(request.followUpDate())
                || !Objects.equals(existing.getNotes(), normalizedNotes);

        LocalDate today = LocalDate.now(clock);
        if (!changed) {
            return followUpMapper.toResponse(existing, today);
        }

        existing.setFollowUpDate(request.followUpDate());
        existing.setNotes(normalizedNotes);

        FollowUp saved = followUpRepository.save(existing);
        activityLogService.record(
                saved.getUser(),
                targetApplication,
                ActivityActionType.FOLLOW_UP_UPDATED,
                "FOLLOW_UP",
                saved.getId(),
                "Updated follow-up for " + targetApplication.getCompanyName() + " ("
                        + targetApplication.getJobTitle() + ") to " + saved.getFollowUpDate()
        );
        return followUpMapper.toResponse(saved, today);
    }

    @Transactional
    public FollowUpResponse updateCompletion(Long userId, Long followUpId, FollowUpCompleteRequest request) {
        FollowUp existing = findOwnedFollowUp(userId, followUpId);
        boolean nextCompleted = Boolean.TRUE.equals(request.completed());
        LocalDate today = LocalDate.now(clock);

        if (nextCompleted && !existing.isCompleted()) {
            existing.setCompleted(true);
            existing.setCompletedAt(Instant.now(clock));
            FollowUp saved = followUpRepository.save(existing);
            JobApplication application = saved.getApplication();
            activityLogService.record(
                    saved.getUser(),
                    application,
                    ActivityActionType.FOLLOW_UP_COMPLETED,
                    "FOLLOW_UP",
                    saved.getId(),
                    "Completed follow-up for " + application.getCompanyName() + " (" + application.getJobTitle() + ")"
            );
            return followUpMapper.toResponse(saved, today);
        }

        if (!nextCompleted && existing.isCompleted()) {
            existing.setCompleted(false);
            existing.setCompletedAt(null);
            FollowUp saved = followUpRepository.save(existing);
            return followUpMapper.toResponse(saved, today);
        }

        return followUpMapper.toResponse(existing, today);
    }

    @Transactional
    public void deleteFollowUp(Long userId, Long followUpId) {
        FollowUp existing = findOwnedFollowUp(userId, followUpId);
        followUpRepository.delete(existing);
    }

    private FollowUp findOwnedFollowUp(Long userId, Long followUpId) {
        return followUpRepository.findByIdAndUserId(followUpId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Follow-up not found"));
    }
}
