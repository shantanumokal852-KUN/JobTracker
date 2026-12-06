package com.jobtracker.service;

import com.jobtracker.dto.analytics.AnalyticsResponse;
import com.jobtracker.dto.analytics.CategoryCountItem;
import com.jobtracker.dto.analytics.MonthlyTrendItem;
import com.jobtracker.dto.dashboard.StatusCountItem;
import com.jobtracker.entity.Interview;
import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.repository.InterviewRepository;
import com.jobtracker.repository.JobApplicationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class AnalyticsService {

    private static final int COMPANY_DISTRIBUTION_LIMIT = 10;
    private static final int MAX_CONTINUOUS_MONTHS = 24;
    private static final DateTimeFormatter MONTH_LABEL_FORMAT =
            DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final JobApplicationRepository applicationRepository;
    private final InterviewRepository interviewRepository;

    public AnalyticsService(
            JobApplicationRepository applicationRepository,
            InterviewRepository interviewRepository
    ) {
        this.applicationRepository = applicationRepository;
        this.interviewRepository = interviewRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse getAnalytics(Long userId, LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BadRequestException("Start date must not be after end date");
        }

        List<JobApplication> filteredApps = loadFilteredApplications(userId, startDate, endDate);
        long total = filteredApps.size();

        Set<Long> applicationIdsWithInterviews = new HashSet<>();
        for (Interview interview : interviewRepository.findAllByUserId(userId)) {
            applicationIdsWithInterviews.add(interview.getApplication().getId());
        }

        Map<ApplicationStatus, Long> statusCounts = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            statusCounts.put(status, 0L);
        }

        long interviewedCount = 0;
        long offerCount = 0;
        long rejectedCount = 0;

        Map<YearMonth, Long> monthlyCounts = new HashMap<>();
        Map<String, CategoryBucket> companyBuckets = new HashMap<>();
        Map<String, CategoryBucket> sourceBuckets = new HashMap<>();

        for (JobApplication app : filteredApps) {
            ApplicationStatus status = app.getStatus();
            statusCounts.merge(status, 1L, Long::sum);

            if (status == ApplicationStatus.INTERVIEW
                    || status == ApplicationStatus.OFFER
                    || applicationIdsWithInterviews.contains(app.getId())) {
                interviewedCount++;
            }
            if (status == ApplicationStatus.OFFER) {
                offerCount++;
            }
            if (status == ApplicationStatus.REJECTED) {
                rejectedCount++;
            }

            YearMonth ym = YearMonth.from(app.getApplicationDate());
            monthlyCounts.merge(ym, 1L, Long::sum);

            String companyDisplay = app.getCompanyName().trim();
            String companyKey = companyDisplay.toLowerCase(Locale.ROOT);
            companyBuckets.computeIfAbsent(companyKey, k -> new CategoryBucket(companyDisplay)).increment();

            String sourceDisplay = (app.getSource() == null || app.getSource().isBlank())
                    ? "Unspecified"
                    : app.getSource().trim();
            String sourceKey = sourceDisplay.toLowerCase(Locale.ROOT);
            sourceBuckets.computeIfAbsent(sourceKey, k -> new CategoryBucket(sourceDisplay)).increment();
        }

        List<StatusCountItem> statusDistribution = new ArrayList<>(ApplicationStatus.values().length);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            statusDistribution.add(new StatusCountItem(status, statusCounts.get(status)));
        }

        List<MonthlyTrendItem> monthlyTrends = buildMonthlyTrends(monthlyCounts, startDate, endDate);
        List<CategoryCountItem> companyDistribution = toSortedCategoryItems(
                companyBuckets,
                total,
                COMPANY_DISTRIBUTION_LIMIT
        );
        List<CategoryCountItem> sourceAnalysis = toSortedCategoryItems(sourceBuckets, total, Integer.MAX_VALUE);

        return new AnalyticsResponse(
                startDate,
                endDate,
                total,
                interviewedCount,
                offerCount,
                rejectedCount,
                calculateRate(interviewedCount, total),
                calculateRate(offerCount, total),
                calculateRate(rejectedCount, total),
                statusDistribution,
                monthlyTrends,
                companyDistribution,
                sourceAnalysis
        );
    }

    private List<JobApplication> loadFilteredApplications(Long userId, LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null) {
            return applicationRepository.findByUserIdAndApplicationDateBetween(userId, startDate, endDate);
        }
        List<JobApplication> all = applicationRepository.findByUserId(userId);
        if (startDate == null && endDate == null) {
            return all;
        }
        return all.stream()
                .filter(app -> startDate == null || !app.getApplicationDate().isBefore(startDate))
                .filter(app -> endDate == null || !app.getApplicationDate().isAfter(endDate))
                .toList();
    }

    private List<MonthlyTrendItem> buildMonthlyTrends(
            Map<YearMonth, Long> monthlyCounts,
            LocalDate startDate,
            LocalDate endDate
    ) {
        if (monthlyCounts.isEmpty() && (startDate == null || endDate == null)) {
            return List.of();
        }

        YearMonth minMonth = startDate != null
                ? YearMonth.from(startDate)
                : monthlyCounts.keySet().stream().min(YearMonth::compareTo).orElseThrow();
        YearMonth maxMonth = endDate != null
                ? YearMonth.from(endDate)
                : monthlyCounts.keySet().stream().max(YearMonth::compareTo).orElseThrow();

        long spanMonths = minMonth.until(maxMonth, java.time.temporal.ChronoUnit.MONTHS) + 1;
        if (spanMonths > MAX_CONTINUOUS_MONTHS || minMonth.isAfter(maxMonth)) {
            return monthlyCounts.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .map(entry -> new MonthlyTrendItem(
                            entry.getKey().toString(),
                            entry.getKey().format(MONTH_LABEL_FORMAT),
                            entry.getValue()
                    ))
                    .toList();
        }

        List<MonthlyTrendItem> items = new ArrayList<>((int) spanMonths);
        YearMonth cursor = minMonth;
        while (!cursor.isAfter(maxMonth)) {
            items.add(new MonthlyTrendItem(
                    cursor.toString(),
                    cursor.format(MONTH_LABEL_FORMAT),
                    monthlyCounts.getOrDefault(cursor, 0L)
            ));
            cursor = cursor.plusMonths(1);
        }
        return items;
    }

    private List<CategoryCountItem> toSortedCategoryItems(
            Map<String, CategoryBucket> buckets,
            long total,
            int limit
    ) {
        return buckets.values().stream()
                .sorted(Comparator.comparingLong(CategoryBucket::getCount).reversed()
                        .thenComparing(CategoryBucket::getDisplayName, String.CASE_INSENSITIVE_ORDER))
                .limit(limit)
                .map(bucket -> new CategoryCountItem(
                        bucket.getDisplayName(),
                        bucket.getCount(),
                        calculateRate(bucket.getCount(), total)
                ))
                .toList();
    }

    private double calculateRate(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0.0;
        }
        return Math.round((numerator * 1000.0) / denominator) / 10.0;
    }

    private static final class CategoryBucket {
        private final String displayName;
        private long count;

        private CategoryBucket(String displayName) {
            this.displayName = displayName;
        }

        private void increment() {
            this.count++;
        }

        private String getDisplayName() {
            return displayName;
        }

        private long getCount() {
            return count;
        }
    }
}
