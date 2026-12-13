package com.jobtracker.service;

import com.jobtracker.dto.analytics.AnalyticsResponse;
import com.jobtracker.dto.analytics.CategoryCountItem;
import com.jobtracker.dto.analytics.MonthlyTrendItem;
import com.jobtracker.dto.dashboard.StatusCountItem;
import com.jobtracker.entity.enums.ApplicationStatus;
import com.jobtracker.exception.BadRequestException;
import com.jobtracker.repository.JobApplicationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AnalyticsService {

    private static final int COMPANY_DISTRIBUTION_LIMIT = 10;
    private static final int MAX_CONTINUOUS_MONTHS = 24;
    private static final List<ApplicationStatus> INTERVIEWED_STATUSES =
            List.of(ApplicationStatus.INTERVIEW, ApplicationStatus.OFFER);
    private static final DateTimeFormatter MONTH_LABEL_FORMAT =
            DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final JobApplicationRepository applicationRepository;

    public AnalyticsService(JobApplicationRepository applicationRepository) {
        this.applicationRepository = applicationRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsResponse getAnalytics(Long userId, LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BadRequestException("Start date must not be after end date");
        }

        Map<ApplicationStatus, Long> statusCounts = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) {
            statusCounts.put(status, 0L);
        }

        long total = 0L;
        for (Object[] row : applicationRepository.countByStatusForUserAndDateRange(userId, startDate, endDate)) {
            ApplicationStatus status = (ApplicationStatus) row[0];
            long count = ((Number) row[1]).longValue();
            statusCounts.put(status, count);
            total += count;
        }

        long offerCount = statusCounts.get(ApplicationStatus.OFFER);
        long rejectedCount = statusCounts.get(ApplicationStatus.REJECTED);

        long interviewedCount = 0L;
        Map<YearMonth, Long> monthlyCounts = new HashMap<>();
        Map<String, CategoryBucket> companyBuckets = new HashMap<>();
        Map<String, CategoryBucket> sourceBuckets = new HashMap<>();

        if (total > 0) {
            interviewedCount = applicationRepository.countInterviewedApplicationsForUserAndDateRange(
                    userId, startDate, endDate, INTERVIEWED_STATUSES
            );

            for (Object[] row : applicationRepository.countMonthlyForUserAndDateRange(userId, startDate, endDate)) {
                int year = ((Number) row[0]).intValue();
                int month = ((Number) row[1]).intValue();
                long count = ((Number) row[2]).longValue();
                monthlyCounts.put(YearMonth.of(year, month), count);
            }

            for (Object[] row : applicationRepository.countByCompanyForUserAndDateRange(userId, startDate, endDate)) {
                String rawCompany = (String) row[0];
                long count = ((Number) row[1]).longValue();
                String companyDisplay = rawCompany == null ? "Unspecified" : rawCompany.trim();
                String companyKey = companyDisplay.toLowerCase(Locale.ROOT);
                companyBuckets.computeIfAbsent(companyKey, k -> new CategoryBucket(companyDisplay)).addCount(count);
            }

            for (Object[] row : applicationRepository.countBySourceForUserAndDateRange(userId, startDate, endDate)) {
                String rawSource = (String) row[0];
                long count = ((Number) row[1]).longValue();
                String sourceDisplay = (rawSource == null || rawSource.isBlank())
                        ? "Unspecified"
                        : rawSource.trim();
                String sourceKey = sourceDisplay.toLowerCase(Locale.ROOT);
                sourceBuckets.computeIfAbsent(sourceKey, k -> new CategoryBucket(sourceDisplay)).addCount(count);
            }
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

        long spanMonths = minMonth.until(maxMonth, ChronoUnit.MONTHS) + 1;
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

        private void addCount(long delta) {
            this.count += delta;
        }

        private String getDisplayName() {
            return displayName;
        }

        private long getCount() {
            return count;
        }
    }
}
