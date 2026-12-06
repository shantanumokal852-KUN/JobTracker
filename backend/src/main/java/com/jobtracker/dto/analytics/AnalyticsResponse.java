package com.jobtracker.dto.analytics;

import com.jobtracker.dto.dashboard.StatusCountItem;

import java.time.LocalDate;
import java.util.List;

public record AnalyticsResponse(
        LocalDate startDate,
        LocalDate endDate,
        long totalApplications,
        long interviewedApplications,
        long offerApplications,
        long rejectedApplications,
        double interviewConversionRate,
        double offerConversionRate,
        double rejectionRate,
        List<StatusCountItem> statusDistribution,
        List<MonthlyTrendItem> monthlyTrends,
        List<CategoryCountItem> companyDistribution,
        List<CategoryCountItem> sourceAnalysis
) {
}
