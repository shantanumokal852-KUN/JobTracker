package com.jobtracker.dto.dashboard;

import com.jobtracker.dto.application.ApplicationResponse;
import com.jobtracker.dto.interview.InterviewResponse;

import java.util.List;

public record DashboardResponse(
        DashboardSummary summary,
        List<StatusCountItem> statusDistribution,
        List<MonthlyActivityItem> monthlyActivity,
        List<InterviewTrendItem> interviewTrends,
        List<ApplicationResponse> recentApplications,
        List<InterviewResponse> upcomingInterviews,
        List<ActivityLogResponse> recentActivity
) {
}
