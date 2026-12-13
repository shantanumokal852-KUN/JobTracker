package com.jobtracker.service;

import com.jobtracker.dto.PagedResponse;
import com.jobtracker.dto.application.ApplicationRequest;
import com.jobtracker.dto.application.ApplicationResponse;
import com.jobtracker.dto.application.ApplicationStatusUpdateRequest;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.exception.ResourceNotFoundException;
import com.jobtracker.mapper.ApplicationMapper;
import com.jobtracker.repository.ActivityLogRepository;
import com.jobtracker.repository.JobApplicationRepository;
import com.jobtracker.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobApplicationService {

    private final JobApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final ActivityLogRepository activityLogRepository;
    private final ActivityLogService activityLogService;
    private final ApplicationMapper applicationMapper;

    public JobApplicationService(
            JobApplicationRepository applicationRepository,
            UserRepository userRepository,
            ActivityLogRepository activityLogRepository,
            ActivityLogService activityLogService,
            ApplicationMapper applicationMapper
    ) {
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.activityLogRepository = activityLogRepository;
        this.activityLogService = activityLogService;
        this.applicationMapper = applicationMapper;
    }

    @Transactional(readOnly = true)
    public PagedResponse<ApplicationResponse> listApplications(
            Long userId,
            ApplicationStatus status,
            String search,
            int page,
            int size,
            String sortDir
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(direction, "applicationDate").and(Sort.by(Sort.Direction.DESC, "createdAt"));
        Pageable pageable = PageRequest.of(safePage, safeSize, sort);

        String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<JobApplication> entityPage = normalizedSearch == null
                ? applicationRepository.findUserApplications(userId, status, pageable)
                : applicationRepository.searchUserApplications(userId, status, normalizedSearch, pageable);
        Page<ApplicationResponse> result = entityPage.map(applicationMapper::toResponse);

        return PagedResponse.from(result);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse getApplication(Long userId, Long applicationId) {
        JobApplication application = findOwnedApplication(userId, applicationId);
        return applicationMapper.toResponse(application);
    }

    @Transactional
    public ApplicationResponse createApplication(Long userId, ApplicationRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        JobApplication entity = new JobApplication();
        entity.setUser(user);
        applicationMapper.applyRequest(request, entity);

        JobApplication saved = applicationRepository.save(entity);
        activityLogService.record(
                user,
                saved,
                ActivityActionType.APPLICATION_CREATED,
                "APPLICATION",
                saved.getId(),
                "Added application for " + saved.getJobTitle() + " at " + saved.getCompanyName()
        );
        return applicationMapper.toResponse(saved);
    }

    @Transactional
    public ApplicationResponse updateApplication(Long userId, Long applicationId, ApplicationRequest request) {
        JobApplication existing = findOwnedApplication(userId, applicationId);
        ApplicationStatus previousStatus = existing.getStatus();

        applicationMapper.applyRequest(request, existing);
        JobApplication saved = applicationRepository.save(existing);

        ActivityActionType action = previousStatus != saved.getStatus()
                ? ActivityActionType.STATUS_CHANGED
                : ActivityActionType.APPLICATION_UPDATED;
        String detail = previousStatus != saved.getStatus()
                ? "Changed status for " + saved.getCompanyName() + " (" + saved.getJobTitle() + ") from " + previousStatus + " to " + saved.getStatus()
                : "Updated application for " + saved.getJobTitle() + " at " + saved.getCompanyName();

        activityLogService.record(saved.getUser(), saved, action, "APPLICATION", saved.getId(), detail);
        return applicationMapper.toResponse(saved);
    }

    @Transactional
    public ApplicationResponse updateStatus(Long userId, Long applicationId, ApplicationStatusUpdateRequest request) {
        JobApplication existing = findOwnedApplication(userId, applicationId);
        ApplicationStatus previousStatus = existing.getStatus();
        if (previousStatus != request.status()) {
            existing.setStatus(request.status());
            existing = applicationRepository.save(existing);
            activityLogService.record(
                    existing.getUser(),
                    existing,
                    ActivityActionType.STATUS_CHANGED,
                    "APPLICATION",
                    existing.getId(),
                    "Changed status for " + existing.getCompanyName() + " (" + existing.getJobTitle() + ") from " + previousStatus + " to " + existing.getStatus()
            );
        }
        return applicationMapper.toResponse(existing);
    }

    @Transactional
    public void deleteApplication(Long userId, Long applicationId) {
        JobApplication existing = findOwnedApplication(userId, applicationId);
        User owner = existing.getUser();
        String summary = "Deleted application for " + existing.getJobTitle() + " at " + existing.getCompanyName();

        activityLogRepository.clearApplicationReference(applicationId);
        applicationRepository.delete(existing);
        activityLogService.record(owner, null, ActivityActionType.APPLICATION_DELETED, "APPLICATION", applicationId, summary);
    }

    @Transactional(readOnly = true)
    public JobApplication findOwnedApplication(Long userId, Long applicationId) {
        return applicationRepository.findByIdAndUserId(applicationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found"));
    }
}
