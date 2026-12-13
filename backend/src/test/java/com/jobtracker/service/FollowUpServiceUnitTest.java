package com.jobtracker.service;

import com.jobtracker.dto.followup.FollowUpCompleteRequest;
import com.jobtracker.dto.followup.FollowUpRequest;
import com.jobtracker.dto.followup.FollowUpResponse;
import com.jobtracker.entity.FollowUp;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.mapper.FollowUpMapper;
import com.jobtracker.repository.FollowUpRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FollowUpServiceUnitTest {

    @Mock
    private FollowUpRepository followUpRepository;
    @Mock
    private JobApplicationService jobApplicationService;
    @Mock
    private ActivityLogService activityLogService;

    private FollowUpService service;

    @BeforeEach
    void setUp() {
        service = new FollowUpService(
                followUpRepository,
                jobApplicationService,
                activityLogService,
                new FollowUpMapper()
        );
    }

    @Test
    void createFollowUpShouldFlagOverdueWhenDateInPastAndLog() {
        User user = new User();
        user.setId(1L);
        JobApplication app = new JobApplication();
        app.setId(10L);
        app.setUser(user);
        app.setCompanyName("Stripe");
        app.setJobTitle("SWE Intern");

        LocalDate yesterday = LocalDate.now().minusDays(1);
        FollowUpRequest request = new FollowUpRequest(10L, yesterday, " Send thank-you email ");

        when(jobApplicationService.findOwnedApplication(1L, 10L)).thenReturn(app);
        when(followUpRepository.save(any(FollowUp.class))).thenAnswer(inv -> {
            FollowUp f = inv.getArgument(0);
            f.setId(30L);
            return f;
        });

        FollowUpResponse response = service.createFollowUp(1L, request);

        assertThat(response.id()).isEqualTo(30L);
        assertThat(response.overdue()).isTrue();
        assertThat(response.completed()).isFalse();
        assertThat(response.notes()).isEqualTo("Send thank-you email");

        verify(activityLogService).record(
                eq(user),
                eq(app),
                eq(ActivityActionType.FOLLOW_UP_CREATED),
                eq("FOLLOW_UP"),
                eq(30L),
                eq("Scheduled follow-up for Stripe (SWE Intern) on " + yesterday)
        );
    }

    @Test
    void updateCompletionShouldMarkCompletedClearOverdueAndLog() {
        User user = new User();
        user.setId(1L);
        JobApplication app = new JobApplication();
        app.setId(10L);
        app.setUser(user);
        app.setCompanyName("Stripe");
        app.setJobTitle("SWE Intern");

        FollowUp existing = new FollowUp();
        existing.setId(31L);
        existing.setUser(user);
        existing.setApplication(app);
        existing.setFollowUpDate(LocalDate.now().minusDays(2));
        existing.setCompleted(false);

        when(followUpRepository.findByIdAndUserId(31L, 1L)).thenReturn(Optional.of(existing));
        when(followUpRepository.save(any(FollowUp.class))).thenAnswer(inv -> inv.getArgument(0));

        FollowUpResponse completed = service.updateCompletion(1L, 31L, new FollowUpCompleteRequest(true));
        assertThat(completed.completed()).isTrue();
        assertThat(completed.overdue()).isFalse();
        assertThat(completed.completedAt()).isNotNull();

        verify(activityLogService).record(
                eq(user),
                eq(app),
                eq(ActivityActionType.FOLLOW_UP_COMPLETED),
                eq("FOLLOW_UP"),
                eq(31L),
                eq("Completed follow-up for Stripe (SWE Intern)")
        );
    }

    @Test
    void listFollowUpsShouldRejectInvalidFilter() {
        assertThatThrownBy(() -> service.listFollowUps(1L, "invalid", null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid filter");
    }

    @Test
    void listFollowUpsShouldUseDatabaseFiltersAndUtcTodayBoundaries() {
        Clock fixedUtc = Clock.fixed(Instant.parse("2026-12-13T23:45:00Z"), ZoneOffset.UTC);
        FollowUpService utcService = new FollowUpService(
                followUpRepository,
                jobApplicationService,
                activityLogService,
                new FollowUpMapper(),
                fixedUtc
        );

        User user = new User();
        user.setId(1L);
        JobApplication app = new JobApplication();
        app.setId(10L);
        app.setUser(user);
        app.setCompanyName("Acme");
        app.setJobTitle("SWE");

        FollowUp dueToday = new FollowUp();
        dueToday.setId(41L);
        dueToday.setUser(user);
        dueToday.setApplication(app);
        dueToday.setFollowUpDate(LocalDate.of(2026, 12, 13));
        dueToday.setCompleted(false);

        FollowUp completed = new FollowUp();
        completed.setId(42L);
        completed.setUser(user);
        completed.setApplication(app);
        completed.setFollowUpDate(LocalDate.of(2026, 12, 10));
        completed.setCompleted(true);

        LocalDate expectedUtcToday = LocalDate.of(2026, 12, 13);
        when(followUpRepository.findUpcomingByUserId(1L, expectedUtcToday)).thenReturn(List.of(dueToday));
        when(followUpRepository.findCompletedByUserId(1L)).thenReturn(List.of(completed));

        List<FollowUpResponse> upcomingResults = utcService.listFollowUps(1L, "upcoming", null);
        assertThat(upcomingResults).hasSize(1);
        assertThat(upcomingResults.get(0).overdue()).isFalse();

        List<FollowUpResponse> completedResults = utcService.listFollowUps(1L, "completed", null);
        assertThat(completedResults).hasSize(1);
        assertThat(completedResults.get(0).completed()).isTrue();

        verify(followUpRepository, never()).findAllByUserId(1L);
    }

    @Test
    void updateFollowUpShouldLogActivityOnlyWhenValuesChange() {
        User user = new User();
        user.setId(1L);
        JobApplication app = new JobApplication();
        app.setId(10L);
        app.setUser(user);
        app.setCompanyName("Stripe");
        app.setJobTitle("SWE Intern");

        LocalDate initialDate = LocalDate.of(2026, 12, 20);
        FollowUp existing = new FollowUp();
        existing.setId(55L);
        existing.setUser(user);
        existing.setApplication(app);
        existing.setFollowUpDate(initialDate);
        existing.setNotes("Initial note");
        existing.setCompleted(false);

        when(followUpRepository.findByIdAndUserId(55L, 1L)).thenReturn(Optional.of(existing));
        when(followUpRepository.save(any(FollowUp.class))).thenAnswer(inv -> inv.getArgument(0));

        // Unchanged payload must not trigger duplicate activity log or redundant save
        FollowUpResponse unchanged = service.updateFollowUp(
                1L,
                55L,
                new FollowUpRequest(10L, initialDate, "  Initial note ")
        );
        assertThat(unchanged.notes()).isEqualTo("Initial note");
        verify(followUpRepository, never()).save(any(FollowUp.class));
        verify(activityLogService, never()).record(any(), any(), any(), any(), any(), any());

        // Real edit records FOLLOW_UP_UPDATED once
        LocalDate nextDate = LocalDate.of(2026, 12, 22);
        FollowUpResponse updated = service.updateFollowUp(
                1L,
                55L,
                new FollowUpRequest(10L, nextDate, "Updated note")
        );
        assertThat(updated.followUpDate()).isEqualTo(nextDate);
        assertThat(updated.notes()).isEqualTo("Updated note");

        verify(followUpRepository, times(1)).save(existing);
        verify(activityLogService, times(1)).record(
                eq(user),
                eq(app),
                eq(ActivityActionType.FOLLOW_UP_UPDATED),
                eq("FOLLOW_UP"),
                eq(55L),
                eq("Updated follow-up for Stripe (SWE Intern) to " + nextDate)
        );
    }
}
