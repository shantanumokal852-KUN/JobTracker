export type ApplicationStatus =
  | 'SAVED'
  | 'APPLIED'
  | 'ASSESSMENT'
  | 'INTERVIEW'
  | 'OFFER'
  | 'REJECTED'
  | 'WITHDRAWN';

export type JobType =
  | 'FULL_TIME'
  | 'PART_TIME'
  | 'INTERNSHIP'
  | 'CONTRACT'
  | 'FREELANCE';

export type WorkMode = 'ONSITE' | 'REMOTE' | 'HYBRID';

export interface JobApplication {
  id: number;
  companyName: string;
  jobTitle: string;
  jobDescription: string | null;
  location: string | null;
  jobType: JobType | null;
  workMode: WorkMode | null;
  salaryRange: string | null;
  jobUrl: string | null;
  applicationDate: string;
  status: ApplicationStatus;
  source: string | null;
  notes: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface ApplicationRequest {
  companyName: string;
  jobTitle: string;
  jobDescription: string | null;
  location: string | null;
  jobType: JobType | null;
  workMode: WorkMode | null;
  salaryRange: string | null;
  jobUrl: string | null;
  applicationDate: string;
  status: ApplicationStatus;
  source: string | null;
  notes: string | null;
}

export interface PagedResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface ApplicationListParams {
  status?: ApplicationStatus | '';
  search?: string;
  page?: number;
  size?: number;
  sortDir?: 'asc' | 'desc';
}
