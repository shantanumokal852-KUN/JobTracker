package com.jobtracker.service;

import com.jobtracker.dto.PagedResponse;
import com.jobtracker.dto.application.ApplicationRequest;
import com.jobtracker.dto.application.ApplicationResponse;
import com.jobtracker.dto.application.ApplicationStatusUpdateRequest;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.JobType;
import com.jobtracker.entity.enums.WorkMode;
import com.jobtracker.exception.ResourceNotFoundException;
import com.jobtracker.mapper.ApplicationMapper;
import com.jobtracker.repository.ActivityLogRepository;
import com.jobtracker.repository.JobApplicationRepository;
import com.jobtracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceUnitTest {

    @Mock
    private JobApplicationRepository applicationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ActivityLogRepository activityLogRepository;
    @Mock
    private ActivityLogService activityLogService;

    private JobApplicationService service;

    @BeforeEach
    void setUp() {
        service = new JobApplicationService(
                applicationRepository,
                userRepository,
                activityLogRepository,
                activityLogService,
                new ApplicationMapper()
        );
    }

    @Test
    void createApplicationShouldSaveAndLogActivity() {
        User user = new User();
        user.setId(1L);

        ApplicationRequest request = new ApplicationRequest(
                "  Acme Corp ",
                " Software Engineer ",
                "Build backend APIs",
                "Remote",
                JobType.FULL_TIME,
                WorkMode.REMOTE,
                "$120k",
                "https://acme.example.com/jobs/1",
                LocalDate.of(2026, 11, 15),
                ApplicationStatus.APPLIED,
                "LinkedIn",
                "Referred by Alex"
        );

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(applicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> {
            JobApplication saved = inv.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        ApplicationResponse response = service.createApplication(1L, request);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.companyName()).isEqualTo("Acme Corp");
        assertThat(response.jobTitle()).isEqualTo("Software Engineer");
        assertThat(response.status()).isEqualTo(ApplicationStatus.APPLIED);

        verify(activityLogService).record(
                eq(user),
                any(JobApplication.class),
                eq(ActivityActionType.APPLICATION_CREATED),
                eq("APPLICATION"),
                eq(10L),
                eq("Added application for Software Engineer at Acme Corp")
        );
    }

    @Test
    void listApplicationsShouldNormalizeSearchClampPaginationAndSort() {
        JobApplication entity = buildApplication(5L, 1L, ApplicationStatus.INTERVIEW);
        when(applicationRepository.searchUserApplications(eq(1L), eq(ApplicationStatus.INTERVIEW), eq("acme"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        PagedResponse<ApplicationResponse> page = service.listApplications(
                1L,
                ApplicationStatus.INTERVIEW,
                "  acme  ",
                -2,
                500,
                "asc"
        );

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).id()).isEqualTo(5L);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(applicationRepository).searchUserApplications(
                eq(1L),
                eq(ApplicationStatus.INTERVIEW),
                eq("acme"),
                pageableCaptor.capture()
        );

        Pageable captured = pageableCaptor.getValue();
        assertThat(captured.getPageNumber()).isEqualTo(0);
        assertThat(captured.getPageSize()).isEqualTo(100);
        assertThat(captured.getSort().getOrderFor("applicationDate")).isNotNull();
        assertThat(captured.getSort().getOrderFor("applicationDate").getDirection()).isEqualTo(Sort.Direction.ASC);
    }

    @Test
    void listApplicationsWithoutSearchShouldUseNonWildcardRepositoryQuery() {
        JobApplication entity = buildApplication(8L, 1L, ApplicationStatus.APPLIED);
        when(applicationRepository.findUserApplications(eq(1L), eq(ApplicationStatus.APPLIED), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entity)));

        PagedResponse<ApplicationResponse> page = service.listApplications(
                1L,
                ApplicationStatus.APPLIED,
                "   ",
                0,
                10,
                "desc"
        );

        assertThat(page.content()).hasSize(1);
        verify(applicationRepository).findUserApplications(eq(1L), eq(ApplicationStatus.APPLIED), any(Pageable.class));
        verify(applicationRepository, never()).searchUserApplications(any(), any(), any(), any());
    }

    @Test
    void updateStatusShouldSkipSaveWhenStatusUnchangedAndLogWhenChanged() {
        JobApplication app = buildApplication(7L, 1L, ApplicationStatus.APPLIED);
        when(applicationRepository.findByIdAndUserId(7L, 1L)).thenReturn(Optional.of(app));

        ApplicationResponse unchanged = service.updateStatus(1L, 7L, new ApplicationStatusUpdateRequest(ApplicationStatus.APPLIED));
        assertThat(unchanged.status()).isEqualTo(ApplicationStatus.APPLIED);
        verify(applicationRepository, never()).save(any());
        verify(activityLogService, never()).record(any(), any(), any(), any(), any(), any());

        when(applicationRepository.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));
        ApplicationResponse changed = service.updateStatus(1L, 7L, new ApplicationStatusUpdateRequest(ApplicationStatus.OFFER));
        assertThat(changed.status()).isEqualTo(ApplicationStatus.OFFER);
        verify(activityLogService).record(
                eq(app.getUser()),
                eq(app),
                eq(ActivityActionType.STATUS_CHANGED),
                eq("APPLICATION"),
                eq(7L),
                eq("Changed status for Beta Inc (Backend Intern) from APPLIED to OFFER")
        );
    }

    @Test
    void deleteApplicationShouldClearActivityReferenceDeleteAndLog() {
        JobApplication app = buildApplication(12L, 1L, ApplicationStatus.SAVED);
        when(applicationRepository.findByIdAndUserId(12L, 1L)).thenReturn(Optional.of(app));

        service.deleteApplication(1L, 12L);

        verify(activityLogRepository).clearApplicationReference(12L);
        verify(applicationRepository).delete(app);
        verify(activityLogService).record(
                eq(app.getUser()),
                isNull(),
                eq(ActivityActionType.APPLICATION_DELETED),
                eq("APPLICATION"),
                eq(12L),
                eq("Deleted application for Backend Intern at Beta Inc")
        );
    }

    @Test
    void getApplicationShouldThrowNotFoundWhenNotOwned() {
        when(applicationRepository.findByIdAndUserId(99L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getApplication(2L, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Job application not found");
    }

    private JobApplication buildApplication(Long id, Long userId, ApplicationStatus status) {
        User user = new User();
        user.setId(userId);

        JobApplication app = new JobApplication();
        app.setId(id);
        app.setUser(user);
        app.setCompanyName("Beta Inc");
        app.setJobTitle("Backend Intern");
        app.setApplicationDate(LocalDate.of(2026, 11, 20));
        app.setStatus(status);
        return app;
    }
}
