package com.jobtracker.service;

import com.jobtracker.dto.goal.GoalRequest;
import com.jobtracker.dto.goal.GoalResponse;
import com.jobtracker.entity.Goal;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.ActivityActionType;
import com.jobtracker.entity.enums.GoalPeriodType;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.exception.ConflictException;
import com.jobtracker.exception.ResourceNotFoundException;
import com.jobtracker.mapper.GoalMapper;
import com.jobtracker.repository.GoalRepository;
import com.jobtracker.repository.JobApplicationRepository;
import com.jobtracker.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;

@Service
public class GoalService {

    private final GoalRepository goalRepository;
    private final JobApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;
    private final GoalMapper goalMapper;

    public GoalService(
            GoalRepository goalRepository,
            JobApplicationRepository applicationRepository,
            UserRepository userRepository,
            ActivityLogService activityLogService,
            GoalMapper goalMapper
    ) {
        this.goalRepository = goalRepository;
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.activityLogService = activityLogService;
        this.goalMapper = goalMapper;
    }

    @Transactional(readOnly = true)
    public List<GoalResponse> listGoals(Long userId) {
        List<Goal> goals = goalRepository.findByUserIdOrderByStartDateDesc(userId);
        if (goals.isEmpty()) {
            return List.of();
        }

        LocalDate minStart = goals.stream()
                .map(Goal::getStartDate)
                .min(LocalDate::compareTo)
                .orElseThrow();
        LocalDate maxEnd = goals.stream()
                .map(Goal::getEndDate)
                .max(LocalDate::compareTo)
                .orElseThrow();

        NavigableMap<LocalDate, Long> dailyCounts = new TreeMap<>();
        for (Object[] row : applicationRepository.countDailyByUserIdAndDateBetween(userId, minStart, maxEnd)) {
            LocalDate date = (LocalDate) row[0];
            long count = ((Number) row[1]).longValue();
            dailyCounts.put(date, count);
        }

        return goals.stream()
                .map(goal -> {
                    long completedCount = dailyCounts
                            .subMap(goal.getStartDate(), true, goal.getEndDate(), true)
                            .values()
                            .stream()
                            .mapToLong(Long::longValue)
                            .sum();
                    return goalMapper.toResponse(goal, completedCount);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public GoalResponse getGoal(Long userId, Long goalId) {
        Goal goal = findOwnedGoal(userId, goalId);
        return toEnrichedResponse(userId, goal);
    }

    @Transactional
    public GoalResponse createGoal(Long userId, GoalRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        LocalDate endDate = resolveAndValidateEndDate(request.periodType(), request.startDate(), request.endDate());

        goalRepository.findByUserIdAndPeriodTypeAndStartDate(userId, request.periodType(), request.startDate())
                .ifPresent(existing -> {
                    throw new ConflictException("A goal for this period type and start date already exists");
                });

        Goal goal = new Goal();
        goal.setUser(user);
        goal.setPeriodType(request.periodType());
        goal.setTargetCount(request.targetCount());
        goal.setStartDate(request.startDate());
        goal.setEndDate(endDate);
        goal.setTitle(goalMapper.trimToNull(request.title()));

        Goal saved = goalRepository.save(goal);
        activityLogService.record(
                user,
                null,
                ActivityActionType.GOAL_CREATED,
                "GOAL",
                saved.getId(),
                "Set " + saved.getPeriodType().name().toLowerCase() + " target of " + saved.getTargetCount() + " applications"
        );
        return toEnrichedResponse(userId, saved);
    }

    @Transactional
    public GoalResponse updateGoal(Long userId, Long goalId, GoalRequest request) {
        Goal existing = findOwnedGoal(userId, goalId);
        LocalDate endDate = resolveAndValidateEndDate(request.periodType(), request.startDate(), request.endDate());

        goalRepository.findByUserIdAndPeriodTypeAndStartDate(userId, request.periodType(), request.startDate())
                .ifPresent(conflict -> {
                    if (!conflict.getId().equals(goalId)) {
                        throw new ConflictException("Another goal for this period type and start date already exists");
                    }
                });

        existing.setPeriodType(request.periodType());
        existing.setTargetCount(request.targetCount());
        existing.setStartDate(request.startDate());
        existing.setEndDate(endDate);
        existing.setTitle(goalMapper.trimToNull(request.title()));

        Goal saved = goalRepository.save(existing);
        activityLogService.record(
                saved.getUser(),
                null,
                ActivityActionType.GOAL_UPDATED,
                "GOAL",
                saved.getId(),
                "Updated " + saved.getPeriodType().name().toLowerCase() + " target to " + saved.getTargetCount() + " applications"
        );
        return toEnrichedResponse(userId, saved);
    }

    @Transactional
    public void deleteGoal(Long userId, Long goalId) {
        Goal existing = findOwnedGoal(userId, goalId);
        goalRepository.delete(existing);
    }

    private Goal findOwnedGoal(Long userId, Long goalId) {
        return goalRepository.findByIdAndUserId(goalId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Goal not found"));
    }

    private GoalResponse toEnrichedResponse(Long userId, Goal goal) {
        long completedCount = applicationRepository.countByUserIdAndApplicationDateBetween(
                userId,
                goal.getStartDate(),
                goal.getEndDate()
        );
        return goalMapper.toResponse(goal, completedCount);
    }

    private LocalDate resolveAndValidateEndDate(GoalPeriodType periodType, LocalDate startDate, LocalDate requestedEndDate) {
        LocalDate endDate;
        if (requestedEndDate != null) {
            endDate = requestedEndDate;
        } else if (periodType == GoalPeriodType.WEEKLY) {
            endDate = startDate.plusDays(6);
        } else if (startDate.getDayOfMonth() == 1) {
            endDate = startDate.withDayOfMonth(startDate.lengthOfMonth());
        } else {
            endDate = startDate.plusMonths(1).minusDays(1);
        }

        if (endDate.isBefore(startDate)) {
            throw new BadRequestException("End date must not be before start date");
        }

        long inclusiveDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        if (periodType == GoalPeriodType.WEEKLY && inclusiveDays > 7) {
            throw new BadRequestException("Weekly goal period must be between 1 and 7 days");
        }
        if (periodType == GoalPeriodType.MONTHLY && inclusiveDays > 31) {
            throw new BadRequestException("Monthly goal period must be between 1 and 31 days");
        }
        return endDate;
    }
}
