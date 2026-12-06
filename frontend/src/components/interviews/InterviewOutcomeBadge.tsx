import type { InterviewOutcome } from '../../types/interview';
import {
  INTERVIEW_OUTCOME_BADGE_CLASSES,
  INTERVIEW_OUTCOME_LABELS,
} from '../../utils/interviewLabels';

interface InterviewOutcomeBadgeProps {
  outcome: InterviewOutcome;
}

export function InterviewOutcomeBadge({ outcome }: InterviewOutcomeBadgeProps) {
  return (
    <span
      className={`inline-flex items-center rounded-md px-2 py-0.5 text-xs font-medium ${INTERVIEW_OUTCOME_BADGE_CLASSES[outcome]}`}
    >
      {INTERVIEW_OUTCOME_LABELS[outcome]}
    </span>
  );
}
