import type { StatusCountItem } from './dashboard';

export interface MonthlyTrendItem {
  month: string;
  label: string;
  count: number;
}

export interface CategoryCountItem {
  name: string;
  count: number;
  percentage: number;
}

export interface AnalyticsData {
  startDate: string | null;
  endDate: string | null;
  totalApplications: number;
  interviewedApplications: number;
  offerApplications: number;
  rejectedApplications: number;
  interviewConversionRate: number;
  offerConversionRate: number;
  rejectionRate: number;
  statusDistribution: StatusCountItem[];
  monthlyTrends: MonthlyTrendItem[];
  companyDistribution: CategoryCountItem[];
  sourceAnalysis: CategoryCountItem[];
}

export interface AnalyticsFilterParams {
  startDate?: string;
  endDate?: string;
}
