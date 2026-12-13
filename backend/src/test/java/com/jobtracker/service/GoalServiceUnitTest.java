package com.jobtracker.service;

import com.jobtracker.dto.goal.GoalRequest;
import com.jobtracker.dto.goal.GoalResponse;
import com.jobtracker.entity.Goal;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.entity.enums.GoalPeriodType;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.exception.ConflictException;
import com.jobtracker.mapper.GoalMapper;
import com.jobtracker.repository.GoalRepository;
import com.jobtracker.repository.JobApplicationRepository;
import com.jobtracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoalServiceUnitTest {

    @Mock
    private GoalRepository goalRepository;
    @Mock
    private JobApplicationRepository applicationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ActivityLogService activityLogService;

    private GoalService service;

    @BeforeEach
    void setUp() {
        service = new GoalService(
                goalRepository,
                applicationRepository,
                userRepository,
                activityLogService,
                new GoalMapper()
        );
    }

    @Test
    void createGoalShouldComputeWeeklyEndDateTrackProgressAndLog() {
        User user = new User();
        user.setId(1L);

        LocalDate start = LocalDate.of(2026, 12, 7);
        LocalDate expectedEnd = LocalDate.of(2026, 12, 13);
        GoalRequest request = new GoalRequest(GoalPeriodType.WEEKLY, 10, start, null, "  Sprint Week ");

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(goalRepository.findByUserIdAndPeriodTypeAndStartDate(1L, GoalPeriodType.WEEKLY, start))
                .thenReturn(Optional.empty());
        when(goalRepository.save(any(Goal.class))).thenAnswer(inv -> {
            Goal g = inv.getArgument(0);
            g.setId(21L);
            return g;
        });
        when(applicationRepository.countByUserIdAndApplicationDateBetween(1L, start, expectedEnd))
                .thenReturn(6L);

        GoalResponse response = service.createGoal(1L, request);

        assertThat(response.id()).isEqualTo(21L);
        assertThat(response.endDate()).isEqualTo(expectedEnd);
        assertThat(response.completedCount()).isEqualTo(6L);
        assertThat(response.progressPercentage()).isEqualTo(60.0);
        assertThat(response.achieved()).isFalse();
        assertThat(response.title()).isEqualTo("Sprint Week");

        verify(activityLogService).record(
                eq(user),
                isNull(),
                eq(ActivityActionType.GOAL_CREATED),
                eq("GOAL"),
                eq(21L),
                eq("Set weekly target of 10 applications")
        );
    }

    @Test
    void createGoalShouldRejectDuplicatePeriodAndInvalidDateRange() {
        User user = new User();
        user.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        LocalDate start = LocalDate.of(2026, 12, 1);
        GoalRequest invalidDates = new GoalRequest(
                GoalPeriodType.MONTHLY,
                20,
                start,
                LocalDate.of(2026, 11, 25),
                null
        );
        assertThatThrownBy(() -> service.createGoal(1L, invalidDates))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("End date must not be before start date");

        Goal existing = new Goal();
        existing.setId(5L);
        when(goalRepository.findByUserIdAndPeriodTypeAndStartDate(1L, GoalPeriodType.MONTHLY, start))
                .thenReturn(Optional.of(existing));

        GoalRequest duplicate = new GoalRequest(GoalPeriodType.MONTHLY, 20, start, null, null);
        assertThatThrownBy(() -> service.createGoal(1L, duplicate))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void createMonthlyGoalShouldHandleLeapYearAndCapProgressAtHundredPercent() {
        User user = new User();
        user.setId(1L);
        LocalDate febLeapStart = LocalDate.of(2024, 2, 1);
        LocalDate febLeapEnd = LocalDate.of(2024, 2, 29);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(goalRepository.findByUserIdAndPeriodTypeAndStartDate(1L, GoalPeriodType.MONTHLY, febLeapStart))
                .thenReturn(Optional.empty());
        when(goalRepository.save(any(Goal.class))).thenAnswer(inv -> {
            Goal g = inv.getArgument(0);
            g.setId(30L);
            return g;
        });
        when(applicationRepository.countByUserIdAndApplicationDateBetween(1L, febLeapStart, febLeapEnd))
                .thenReturn(15L);

        GoalResponse response = service.createGoal(
                1L,
                new GoalRequest(GoalPeriodType.MONTHLY, 10, febLeapStart, null, null)
        );

        assertThat(response.endDate()).isEqualTo(febLeapEnd);
        assertThat(response.completedCount()).isEqualTo(15L);
        assertThat(response.progressPercentage()).isEqualTo(100.0);
        assertThat(response.achieved()).isTrue();
    }

    @Test
    void listGoalsShouldBatchDailyCountsWithSingleQuery() {
        User user = new User();
        user.setId(1L);

        Goal weekly = new Goal();
        weekly.setId(1L);
        weekly.setUser(user);
        weekly.setPeriodType(GoalPeriodType.WEEKLY);
        weekly.setTargetCount(5);
        weekly.setStartDate(LocalDate.of(2026, 12, 7));
        weekly.setEndDate(LocalDate.of(2026, 12, 13));

        Goal monthly = new Goal();
        monthly.setId(2L);
        monthly.setUser(user);
        monthly.setPeriodType(GoalPeriodType.MONTHLY);
        monthly.setTargetCount(20);
        monthly.setStartDate(LocalDate.of(2026, 12, 1));
        monthly.setEndDate(LocalDate.of(2026, 12, 31));

        when(goalRepository.findByUserIdOrderByStartDateDesc(1L)).thenReturn(List.of(weekly, monthly));
        when(applicationRepository.countDailyByUserIdAndDateBetween(
                1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(List.<Object[]>of(
                        new Object[]{LocalDate.of(2026, 12, 3), 2L},
                        new Object[]{LocalDate.of(2026, 12, 7), 3L},
                        new Object[]{LocalDate.of(2026, 12, 13), 1L},
                        new Object[]{LocalDate.of(2026, 12, 20), 4L}
                ));

        List<GoalResponse> goals = service.listGoals(1L);

        assertThat(goals).hasSize(2);
        assertThat(goals.get(0).id()).isEqualTo(1L);
        assertThat(goals.get(0).completedCount()).isEqualTo(4L); // Dec 7 (3) + Dec 13 (1)
        assertThat(goals.get(1).id()).isEqualTo(2L);
        assertThat(goals.get(1).completedCount()).isEqualTo(10L); // All December dates

        verify(applicationRepository, times(1))
                .countDailyByUserIdAndDateBetween(1L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
        verify(applicationRepository, never()).countByUserIdAndApplicationDateBetween(any(), any(), any());
    }

    @Test
    void createGoalShouldEnforcePeriodLengthLimitsForWeeklyAndMonthlyGoals() {
        User user = new User();
        user.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        LocalDate start = LocalDate.of(2026, 12, 1);

        GoalRequest tooLongWeekly = new GoalRequest(GoalPeriodType.WEEKLY, 5, start, start.plusDays(7), null);
        assertThatThrownBy(() -> service.createGoal(1L, tooLongWeekly))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Weekly goal period must be between 1 and 7 days");

        GoalRequest tooLongMonthly = new GoalRequest(GoalPeriodType.MONTHLY, 20, start, start.plusDays(31), null);
        assertThatThrownBy(() -> service.createGoal(1L, tooLongMonthly))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Monthly goal period must be between 1 and 31 days");
    }
}
