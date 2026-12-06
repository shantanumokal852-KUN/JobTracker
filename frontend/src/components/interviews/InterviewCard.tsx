import { Link } from 'react-router-dom';
import { Calendar, ExternalLink, Pencil, Trash2, User } from 'lucide-react';
import type { Interview, InterviewOutcome } from '../../types/interview';
import { formatDateTime, getSafeHttpUrl } from '../../utils/applicationLabels';
import {
  INTERVIEW_OUTCOME_OPTIONS,
  INTERVIEW_TYPE_LABELS,
} from '../../utils/interviewLabels';
import { InterviewOutcomeBadge } from './InterviewOutcomeBadge';

interface InterviewCardProps {
  interview: Interview;
  showApplicationLink?: boolean;
  updatingOutcome?: boolean;
  onOutcomeChange: (interview: Interview, outcome: InterviewOutcome) => void;
  onEdit: (interview: Interview) => void;
  onDelete: (interview: Interview) => void;
}

export function InterviewCard({
  interview,
  showApplicationLink = true,
  updatingOutcome = false,
  onOutcomeChange,
  onEdit,
  onDelete,
}: InterviewCardProps) {
  const safeMeetingLink = getSafeHttpUrl(interview.meetingLink);

  return (
    <div className="rounded-lg border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <span className="inline-flex items-center rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700 dark:bg-slate-800 dark:text-slate-300">
              Round {interview.interviewRound} · {INTERVIEW_TYPE_LABELS[interview.interviewType]}
            </span>
            <InterviewOutcomeBadge outcome={interview.outcome} />
          </div>

          {showApplicationLink && (
            <div className="mt-2">
              <Link
                to={`/applications/${interview.applicationId}`}
                className="text-base font-semibold text-slate-900 hover:text-indigo-600 dark:text-slate-100 dark:hover:text-indigo-400"
              >
                {interview.jobTitle}
              </Link>
              <p className="text-sm text-slate-600 dark:text-slate-400">
                {interview.companyName}
              </p>
            </div>
          )}

          <div className="mt-2.5 flex flex-wrap items-center gap-x-5 gap-y-1.5 text-sm text-slate-600 dark:text-slate-400">
            <span className="inline-flex items-center gap-1.5">
              <Calendar className="h-4 w-4 text-slate-400" />
              {formatDateTime(interview.interviewDate)}
            </span>

            {interview.interviewerName && (
              <span className="inline-flex items-center gap-1.5">
                <User className="h-4 w-4 text-slate-400" />
                {interview.interviewerName}
              </span>
            )}

            {safeMeetingLink && (
              <a
                href={safeMeetingLink}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-1 text-indigo-600 hover:underline dark:text-indigo-400"
              >
                <span>Join meeting</span>
                <ExternalLink className="h-3.5 w-3.5" />
              </a>
            )}
          </div>
        </div>

        <div className="flex shrink-0 flex-wrap items-center gap-2">
          <select
            aria-label={`Outcome for Round ${interview.interviewRound} at ${interview.companyName}`}
            value={interview.outcome}
            disabled={updatingOutcome}
            onChange={(e) => onOutcomeChange(interview, e.target.value as InterviewOutcome)}
            className="rounded-md border border-slate-300 bg-white px-2.5 py-1.5 text-xs font-medium text-slate-700 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 disabled:opacity-50 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200"
          >
            {INTERVIEW_OUTCOME_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>

          <button
            type="button"
            onClick={() => onEdit(interview)}
            title="Edit interview"
            className="rounded-md border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50 hover:text-slate-900 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800 dark:hover:text-slate-100"
          >
            <Pencil className="h-4 w-4" />
          </button>

          <button
            type="button"
            onClick={() => onDelete(interview)}
            title="Delete interview"
            className="rounded-md border border-slate-200 p-1.5 text-slate-600 hover:border-red-200 hover:bg-red-50 hover:text-red-600 dark:border-slate-700 dark:text-slate-300 dark:hover:border-red-900/60 dark:hover:bg-red-950/40 dark:hover:text-red-400"
          >
            <Trash2 className="h-4 w-4" />
          </button>
        </div>
      </div>

      {interview.notes && (
        <div className="mt-4 border-t border-slate-100 pt-3 dark:border-slate-800">
          <p className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
            Notes
          </p>
          <p className="mt-1 whitespace-pre-wrap text-sm text-slate-700 dark:text-slate-300">
            {interview.notes}
          </p>
        </div>
      )}
    </div>
  );
}
