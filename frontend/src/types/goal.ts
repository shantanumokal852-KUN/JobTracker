export type GoalPeriodType = 'WEEKLY' | 'MONTHLY';

export interface Goal {
  id: number;
  periodType: GoalPeriodType;
  targetCount: number;
  completedCount: number;
  progressPercentage: number;
  achieved: boolean;
  startDate: string;
  endDate: string;
  title: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface GoalRequest {
  periodType: GoalPeriodType;
  targetCount: number;
  startDate: string;
  endDate: string | null;
  title: string | null;
}
