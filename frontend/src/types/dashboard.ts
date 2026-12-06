import type { ApplicationStatus, JobApplication } from './application';
import type { Interview } from './interview';

export interface DashboardSummary {
  totalApplications: number;
  appliedCount: number;
  interviewsCount: number;
  offersCount: number;
  rejectionsCount: number;
}

export interface StatusCountItem {
  status: ApplicationStatus;
  count: number;
}

export interface MonthlyActivityItem {
  month: string;
  label: string;
  applicationsCount: number;
  interviewsCount: number;
}

export interface InterviewTrendItem {
  month: string;
  label: string;
  total: number;
  passed: number;
  failed: number;
  pending: number;
}

export interface ActivityLogItem {
  id: number;
  actionType: string;
  entityType: string;
  entityId: number | null;
  description: string;
  createdAt: string;
}

export interface DashboardData {
  summary: DashboardSummary;
  statusDistribution: StatusCountItem[];
  monthlyActivity: MonthlyActivityItem[];
  interviewTrends: InterviewTrendItem[];
  recentApplications: JobApplication[];
  upcomingInterviews: Interview[];
  recentActivity: ActivityLogItem[];
}
