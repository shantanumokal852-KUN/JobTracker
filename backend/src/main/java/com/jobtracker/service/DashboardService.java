package com.jobtracker.service;

import com.jobtracker.dto.application.ApplicationResponse;
import com.jobtracker.dto.dashboard.ActivityLogResponse;
import com.jobtracker.dto.dashboard.DashboardResponse;
import com.jobtracker.dto.dashboard.DashboardSummary;
import com.jobtracker.dto.dashboard.InterviewTrendItem;
import com.jobtracker.dto.dashboard.MonthlyActivityItem;
import com.jobtracker.dto.dashboard.StatusCountItem;
import com.jobtracker.dto.interview.InterviewResponse;
import com.jobtracker.entity.ActivityLog;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.mapper.ApplicationMapper;
import com.jobtracker.mapper.InterviewMapper;
import com.jobtracker.repository.ActivityLogRepository;
import com.jobtracker.repository.InterviewRepository;
import com.jobtracker.repository.JobApplicationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class DashboardService {

    private static final int MONTHS_WINDOW = 6;
    private static final int UPCOMING_INTERVIEWS_LIMIT = 5;
    private static final int RECENT_ACTIVITY_LIMIT = 10;
    private static final DateTimeFormatter MONTH_LABEL_FORMAT =
            DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final JobApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;
    private final ActivityLogRepository activityLogRepository;
    private final ApplicationMapper applicationMapper;
    private final InterviewMapper interviewMapper;
    private final Clock clock;

    public DashboardService(
            JobApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            ActivityLogRepository activityLogRepository,
            ApplicationMapper applicationMapper,
            InterviewMapper interviewMapper
    ) {
        this(
                applicationRepository,
                interviewRepository,
                activityLogRepository,
                applicationMapper,
                interviewMapper,
                Clock.systemUTC()
        );
    }

    @Autowired
    public DashboardService(
            JobApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            ActivityLogRepository activityLogRepository,
            ApplicationMapper applicationMapper,
            InterviewMapper interviewMapper,
            Clock clock
    ) {
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.activityLogRepository = activityLogRepository;
        this.applicationMapper = applicationMapper;
        this.interviewMapper = interviewMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(Long userId) {
        Map<ApplicationStatus, Long> statusCounts = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            statusCounts.put(status, 0L);
        }

        long totalApplications = 0L;
        for (Object[] row : applicationRepository.countByStatusForUserAndDateRange(userId, null, null)) {
            ApplicationStatus status = (ApplicationStatus) row[0];
            long count = ((Number) row[1]).longValue();
            statusCounts.put(status, count);
            totalApplications += count;
        }

        long totalInterviews = interviewRepository.countByUserId(userId);

        DashboardSummary summary = new DashboardSummary(
                totalApplications,
                statusCounts.get(ApplicationStatus.APPLIED),
                totalInterviews,
                statusCounts.get(ApplicationStatus.OFFER),
                statusCounts.get(ApplicationStatus.REJECTED)
        );

        List<StatusCountItem> statusDistribution = new ArrayList<>(ApplicationStatus.values().length);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            statusDistribution.add(new StatusCountItem(status, statusCounts.get(status)));
        }

        YearMonth currentMonth = YearMonth.now(clock.withZone(ZoneOffset.UTC));
        List<YearMonth> monthWindow = buildMonthWindow(currentMonth, MONTHS_WINDOW);
        LocalDate appWindowStart = monthWindow.get(0).atDay(1);
        Instant interviewWindowStart = appWindowStart.atStartOfDay().toInstant(ZoneOffset.UTC);

        Map<YearMonth, Long> appsByMonth = new HashMap<>();
        for (Object[] row : applicationRepository.countMonthlyForUserAndDateRange(userId, appWindowStart, null)) {
            int year = ((Number) row[0]).intValue();
            int month = ((Number) row[1]).intValue();
            long count = ((Number) row[2]).longValue();
            appsByMonth.put(YearMonth.of(year, month), count);
        }

        Map<YearMonth, long[]> interviewStatsByMonth = new HashMap<>();
        for (Object[] row : interviewRepository.findDateAndOutcomeSince(userId, interviewWindowStart)) {
            Instant interviewDate = (Instant) row[0];
            InterviewOutcome outcome = (InterviewOutcome) row[1];
            YearMonth ym = YearMonth.from(interviewDate.atOffset(ZoneOffset.UTC));
            long[] counts = interviewStatsByMonth.computeIfAbsent(ym, k -> new long[4]);
            counts[0]++;
            if (outcome == InterviewOutcome.PASSED) {
                counts[1]++;
            } else if (outcome == InterviewOutcome.FAILED) {
                counts[2]++;
            } else if (outcome == InterviewOutcome.PENDING) {
                counts[3]++;
            }
        }

        List<MonthlyActivityItem> monthlyActivity = new ArrayList<>(monthWindow.size());
        List<InterviewTrendItem> interviewTrends = new ArrayList<>(monthWindow.size());
        for (YearMonth ym : monthWindow) {
            String key = ym.toString();
            String label = ym.format(MONTH_LABEL_FORMAT);
            long[] iCounts = interviewStatsByMonth.getOrDefault(ym, new long[4]);

            monthlyActivity.add(new MonthlyActivityItem(
                    key,
                    label,
                    appsByMonth.getOrDefault(ym, 0L),
                    iCounts[0]
            ));

            interviewTrends.add(new InterviewTrendItem(
                    key,
                    label,
                    iCounts[0],
                    iCounts[1],
                    iCounts[2],
                    iCounts[3]
            ));
        }

        List<ApplicationResponse> recentApplications = applicationRepository
                .findTop5ByUserIdOrderByApplicationDateDescCreatedAtDesc(userId)
                .stream()
                .map(applicationMapper::toResponse)
                .toList();

        List<InterviewResponse> upcomingInterviews = interviewRepository
                .findUpcomingByUserId(
                        userId,
                        Instant.now(clock),
                        InterviewOutcome.PENDING,
                        PageRequest.of(0, UPCOMING_INTERVIEWS_LIMIT)
                )
                .stream()
                .map(interviewMapper::toResponse)
                .toList();

        List<ActivityLogResponse> recentActivity = activityLogRepository
                .findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, RECENT_ACTIVITY_LIMIT))
                .stream()
                .map(this::toActivityResponse)
                .toList();

        return new DashboardResponse(
                summary,
                statusDistribution,
                monthlyActivity,
                interviewTrends,
                recentApplications,
                upcomingInterviews,
                recentActivity
        );
    }

    private List<YearMonth> buildMonthWindow(YearMonth endMonth, int count) {
        List<YearMonth> months = new ArrayList<>(count);
        for (int i = count - 1; i >= 0; i--) {
            months.add(endMonth.minusMonths(i));
        }
        return months;
    }

    private ActivityLogResponse toActivityResponse(ActivityLog log) {
        return new ActivityLogResponse(
                log.getId(),
                log.getActionType(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDescription(),
                log.getCreatedAt()
        );
    }
}
