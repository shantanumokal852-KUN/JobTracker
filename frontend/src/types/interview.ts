export type InterviewType =
  | 'PHONE_SCREEN'
  | 'TECHNICAL'
  | 'BEHAVIORAL'
  | 'SYSTEM_DESIGN'
  | 'HR'
  | 'FINAL'
  | 'OTHER';

export type InterviewOutcome =
  | 'PENDING'
  | 'PASSED'
  | 'FAILED'
  | 'CANCELLED'
  | 'RESCHEDULED';

export type InterviewFilter = 'all' | 'upcoming' | 'completed';

export interface Interview {
  id: number;
  applicationId: number;
  companyName: string;
  jobTitle: string;
  interviewDate: string;
  interviewType: InterviewType;
  interviewRound: number;
  interviewerName: string | null;
  meetingLink: string | null;
  notes: string | null;
  outcome: InterviewOutcome;
  createdAt: string;
  updatedAt: string;
}

export interface InterviewRequest {
  applicationId: number;
  interviewDate: string;
  interviewType: InterviewType;
  interviewRound: number;
  interviewerName: string | null;
  meetingLink: string | null;
  notes: string | null;
  outcome: InterviewOutcome;
}
