package com.jobtracker.service;

import com.jobtracker.dto.dashboard.DashboardResponse;
import com.jobtracker.entity.ActivityLog;
import com.jobtracker.entity.Interview;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.entity.enums.InterviewType;
import com.jobtracker.mapper.ApplicationMapper;
import com.jobtracker.mapper.InterviewMapper;
import com.jobtracker.repository.ActivityLogRepository;
import com.jobtracker.repository.InterviewRepository;
import com.jobtracker.repository.JobApplicationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceUnitTest {

    @Mock
    private JobApplicationRepository applicationRepository;
    @Mock
    private InterviewRepository interviewRepository;
    @Mock
    private ActivityLogRepository activityLogRepository;

    private DashboardService service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-13T12:00:00Z"), ZoneOffset.UTC);
        service = new DashboardService(
                applicationRepository,
                interviewRepository,
                activityLogRepository,
                new ApplicationMapper(),
                new InterviewMapper(),
                fixedClock
        );
    }

    @Test
    void getDashboardShouldUseDatabaseAggregatesAndBoundedQueries() {
        User user = new User();
        user.setId(1L);

        JobApplication app1 = new JobApplication();
        app1.setId(1L);
        app1.setUser(user);
        app1.setCompanyName("Acme");
        app1.setJobTitle("Backend Dev");
        app1.setApplicationDate(LocalDate.of(2026, 12, 10));
        app1.setStatus(ApplicationStatus.APPLIED);

        JobApplication app2 = new JobApplication();
        app2.setId(2L);
        app2.setUser(user);
        app2.setCompanyName("Beta");
        app2.setJobTitle("SWE Intern");
        app2.setApplicationDate(LocalDate.of(2026, 12, 12));
        app2.setStatus(ApplicationStatus.OFFER);

        Interview upcoming = new Interview();
        upcoming.setId(5L);
        upcoming.setApplication(app1);
        upcoming.setInterviewDate(Instant.parse("2026-12-15T12:00:00Z"));
        upcoming.setInterviewType(InterviewType.TECHNICAL);
        upcoming.setInterviewRound(1);
        upcoming.setOutcome(InterviewOutcome.PENDING);

        ActivityLog logEntry = new ActivityLog();
        logEntry.setId(9L);
        logEntry.setUser(user);
        logEntry.setActionType(ActivityActionType.APPLICATION_CREATED);
        logEntry.setEntityType("APPLICATION");
        logEntry.setEntityId(1L);
        logEntry.setDescription("Added application for Backend Dev at Acme");

        when(applicationRepository.countByStatusForUserAndDateRange(eq(1L), isNull(), isNull()))
                .thenReturn(List.<Object[]>of(
                        new Object[]{ApplicationStatus.APPLIED, 1L},
                        new Object[]{ApplicationStatus.OFFER, 1L}
                ));
        when(interviewRepository.countByUserId(1L)).thenReturn(1L);
        when(applicationRepository.countMonthlyForUserAndDateRange(eq(1L), any(LocalDate.class), isNull()))
                .thenReturn(List.<Object[]>of(new Object[]{2026, 12, 2L}));
        when(interviewRepository.findDateAndOutcomeSince(eq(1L), any(Instant.class)))
                .thenReturn(List.<Object[]>of(new Object[]{
                        Instant.parse("2026-12-15T12:00:00Z"),
                        InterviewOutcome.PENDING
                }));
        when(applicationRepository.findTop5ByUserIdOrderByApplicationDateDescCreatedAtDesc(1L))
                .thenReturn(List.of(app2, app1));
        when(interviewRepository.findUpcomingByUserId(
                eq(1L),
                any(Instant.class),
                eq(InterviewOutcome.PENDING),
                eq(PageRequest.of(0, 5))))
                .thenReturn(List.of(upcoming));
        when(activityLogRepository.findByUserIdOrderByCreatedAtDesc(eq(1L), any(Pageable.class)))
                .thenReturn(List.of(logEntry));

        DashboardResponse dashboard = service.getDashboard(1L);

        assertThat(dashboard.summary().totalApplications()).isEqualTo(2);
        assertThat(dashboard.summary().appliedCount()).isEqualTo(1);
        assertThat(dashboard.summary().interviewsCount()).isEqualTo(1);
        assertThat(dashboard.summary().offersCount()).isEqualTo(1);
        assertThat(dashboard.summary().rejectionsCount()).isZero();

        assertThat(dashboard.statusDistribution()).hasSize(ApplicationStatus.values().length);
        assertThat(dashboard.monthlyActivity()).hasSize(6);
        assertThat(dashboard.monthlyActivity().get(5).applicationsCount()).isEqualTo(2);
        assertThat(dashboard.monthlyActivity().get(5).interviewsCount()).isEqualTo(1);
        assertThat(dashboard.interviewTrends()).hasSize(6);
        assertThat(dashboard.interviewTrends().get(5).pending()).isEqualTo(1);
        assertThat(dashboard.recentApplications()).hasSize(2);
        assertThat(dashboard.upcomingInterviews()).hasSize(1);
        assertThat(dashboard.recentActivity()).hasSize(1);

        verify(interviewRepository).findUpcomingByUserId(
                eq(1L),
                eq(Instant.now(Clock.fixed(Instant.parse("2026-12-13T12:00:00Z"), ZoneOffset.UTC))),
                eq(InterviewOutcome.PENDING),
                eq(PageRequest.of(0, 5))
        );
    }
}
