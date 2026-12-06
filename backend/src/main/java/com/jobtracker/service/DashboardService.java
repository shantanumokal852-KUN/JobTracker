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
import com.jobtracker.entity.Interview;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.entity.enums.InterviewOutcome;
import com.jobtracker.mapper.ApplicationMapper;
import com.jobtracker.mapper.InterviewMapper;
import com.jobtracker.repository.ActivityLogRepository;
import com.jobtracker.repository.InterviewRepository;
import com.jobtracker.repository.JobApplicationRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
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

    public DashboardService(
            JobApplicationRepository applicationRepository,
            InterviewRepository interviewRepository,
            ActivityLogRepository activityLogRepository,
            ApplicationMapper applicationMapper,
            InterviewMapper interviewMapper
    ) {
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
        this.activityLogRepository = activityLogRepository;
        this.applicationMapper = applicationMapper;
        this.interviewMapper = interviewMapper;
    }

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(Long userId) {
        List<JobApplication> allApplications = applicationRepository.findByUserId(userId);
        List<Interview> allInterviews = interviewRepository.findAllByUserId(userId);

        Map<ApplicationStatus, Long> statusCounts = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            statusCounts.put(status, 0L);
        }
        for (JobApplication app : allApplications) {
            statusCounts.merge(app.getStatus(), 1L, Long::sum);
        }

        DashboardSummary summary = new DashboardSummary(
                allApplications.size(),
                statusCounts.get(ApplicationStatus.APPLIED),
                allInterviews.size(),
                statusCounts.get(ApplicationStatus.OFFER),
                statusCounts.get(ApplicationStatus.REJECTED)
        );

        List<StatusCountItem> statusDistribution = new ArrayList<>(ApplicationStatus.values().length);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            statusDistribution.add(new StatusCountItem(status, statusCounts.get(status)));
        }

        YearMonth currentMonth = YearMonth.now(ZoneOffset.UTC);
        List<YearMonth> monthWindow = buildMonthWindow(currentMonth, MONTHS_WINDOW);

        Map<YearMonth, Long> appsByMonth = new HashMap<>();
        for (JobApplication app : allApplications) {
            YearMonth ym = YearMonth.from(app.getApplicationDate());
            appsByMonth.merge(ym, 1L, Long::sum);
        }

        Map<YearMonth, long[]> interviewStatsByMonth = new HashMap<>();
        for (Interview interview : allInterviews) {
            YearMonth ym = YearMonth.from(interview.getInterviewDate().atOffset(ZoneOffset.UTC));
            long[] counts = interviewStatsByMonth.computeIfAbsent(ym, k -> new long[4]);
            counts[0]++; // total
            if (interview.getOutcome() == InterviewOutcome.PASSED) {
                counts[1]++;
            } else if (interview.getOutcome() == InterviewOutcome.FAILED) {
                counts[2]++;
            } else if (interview.getOutcome() == InterviewOutcome.PENDING) {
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
                .findUpcomingByUserId(userId, Instant.now(), InterviewOutcome.PENDING)
                .stream()
                .limit(UPCOMING_INTERVIEWS_LIMIT)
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
