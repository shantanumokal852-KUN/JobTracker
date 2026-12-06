export type FollowUpFilter = 'all' | 'overdue' | 'upcoming' | 'completed';

export interface FollowUp {
  id: number;
  applicationId: number;
  companyName: string;
  jobTitle: string;
  followUpDate: string;
  notes: string | null;
  completed: boolean;
  overdue: boolean;
  completedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface FollowUpRequest {
  applicationId: number;
  followUpDate: string;
  notes: string | null;
}
