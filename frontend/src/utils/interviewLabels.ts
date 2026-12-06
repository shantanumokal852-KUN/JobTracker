import type { InterviewOutcome, InterviewType } from '../types/interview';

export const INTERVIEW_TYPE_OPTIONS: { value: InterviewType; label: string }[] = [
  { value: 'PHONE_SCREEN', label: 'Phone screen' },
  { value: 'TECHNICAL', label: 'Technical' },
  { value: 'BEHAVIORAL', label: 'Behavioral' },
  { value: 'SYSTEM_DESIGN', label: 'System design' },
  { value: 'HR', label: 'HR' },
  { value: 'FINAL', label: 'Final round' },
  { value: 'OTHER', label: 'Other' },
];

export const INTERVIEW_OUTCOME_OPTIONS: { value: InterviewOutcome; label: string }[] = [
  { value: 'PENDING', label: 'Pending' },
  { value: 'PASSED', label: 'Passed' },
  { value: 'FAILED', label: 'Failed' },
  { value: 'RESCHEDULED', label: 'Rescheduled' },
  { value: 'CANCELLED', label: 'Cancelled' },
];

export const INTERVIEW_TYPE_LABELS: Record<InterviewType, string> = {
  PHONE_SCREEN: 'Phone screen',
  TECHNICAL: 'Technical',
  BEHAVIORAL: 'Behavioral',
  SYSTEM_DESIGN: 'System design',
  HR: 'HR',
  FINAL: 'Final round',
  OTHER: 'Other',
};

export const INTERVIEW_OUTCOME_LABELS: Record<InterviewOutcome, string> = {
  PENDING: 'Pending',
  PASSED: 'Passed',
  FAILED: 'Failed',
  RESCHEDULED: 'Rescheduled',
  CANCELLED: 'Cancelled',
};

export const INTERVIEW_OUTCOME_BADGE_CLASSES: Record<InterviewOutcome, string> = {
  PENDING: 'bg-blue-50 text-blue-700 dark:bg-blue-950/60 dark:text-blue-300',
  PASSED: 'bg-emerald-50 text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-300',
  FAILED: 'bg-red-50 text-red-700 dark:bg-red-950/60 dark:text-red-300',
  RESCHEDULED: 'bg-amber-50 text-amber-700 dark:bg-amber-950/60 dark:text-amber-300',
  CANCELLED: 'bg-zinc-100 text-zinc-700 dark:bg-zinc-800 dark:text-zinc-300',
};

export function toLocalDateTimeInputValue(isoString?: string | null): string {
  const date = isoString ? new Date(isoString) : new Date(Date.now() + 24 * 60 * 60 * 1000);
  if (Number.isNaN(date.getTime())) {
    return '';
  }
  const pad = (n: number) => String(n).padStart(2, '0');
  const y = date.getFullYear();
  const m = pad(date.getMonth() + 1);
  const d = pad(date.getDate());
  const hh = pad(date.getHours());
  const mm = pad(date.getMinutes());
  return `${y}-${m}-${d}T${hh}:${mm}`;
}

export function localDateTimeInputToIso(localValue: string): string {
  const parsed = new Date(localValue);
  return parsed.toISOString();
}
