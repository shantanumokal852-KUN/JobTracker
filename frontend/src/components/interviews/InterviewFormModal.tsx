import { useEffect, useState, type FormEvent } from 'react';
import { X } from 'lucide-react';
import type { JobApplication } from '../../types/application';
import type {
  Interview,
  InterviewOutcome,
  InterviewRequest,
  InterviewType,
} from '../../types/interview';
import { getSafeHttpUrl } from '../../utils/applicationLabels';
import {
  INTERVIEW_OUTCOME_OPTIONS,
  INTERVIEW_TYPE_OPTIONS,
  localDateTimeInputToIso,
  toLocalDateTimeInputValue,
} from '../../utils/interviewLabels';
import { Alert } from '../ui/Alert';

interface InterviewFormModalProps {
  open: boolean;
  interview?: Interview | null;
  applications: JobApplication[];
  lockedApplicationId?: number;
  submitting: boolean;
  error: string | null;
  fieldErrors: Record<string, string>;
  onDismissError?: () => void;
  onClose: () => void;
  onSubmit: (payload: InterviewRequest) => Promise<void> | void;
}

const INPUT_CLASS =
  'mt-1 block w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100';

export function InterviewFormModal({
  open,
  interview,
  applications,
  lockedApplicationId,
  submitting,
  error,
  fieldErrors,
  onDismissError,
  onClose,
  onSubmit,
}: InterviewFormModalProps) {
  const isEditing = Boolean(interview);

  const [applicationId, setApplicationId] = useState<string>('');
  const [interviewDate, setInterviewDate] = useState<string>('');
  const [interviewType, setInterviewType] = useState<InterviewType>('TECHNICAL');
  const [interviewRound, setInterviewRound] = useState<string>('1');
  const [interviewerName, setInterviewerName] = useState<string>('');
  const [meetingLink, setMeetingLink] = useState<string>('');
  const [outcome, setOutcome] = useState<InterviewOutcome>('PENDING');
  const [notes, setNotes] = useState<string>('');
  const [clientErrors, setClientErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!open) return;

    if (interview) {
      setApplicationId(String(interview.applicationId));
      setInterviewDate(toLocalDateTimeInputValue(interview.interviewDate));
      setInterviewType(interview.interviewType);
      setInterviewRound(String(interview.interviewRound));
      setInterviewerName(interview.interviewerName ?? '');
      setMeetingLink(interview.meetingLink ?? '');
      setOutcome(interview.outcome);
      setNotes(interview.notes ?? '');
    } else {
      const defaultAppId =
        lockedApplicationId ?? (applications.length > 0 ? applications[0].id : undefined);
      setApplicationId(defaultAppId !== undefined ? String(defaultAppId) : '');
      setInterviewDate(toLocalDateTimeInputValue(null));
      setInterviewType('TECHNICAL');
      setInterviewRound('1');
      setInterviewerName('');
      setMeetingLink('');
      setOutcome('PENDING');
      setNotes('');
    }
    setClientErrors({});
  }, [open, interview, lockedApplicationId, applications]);

  useEffect(() => {
    if (!open) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !submitting) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [open, submitting, onClose]);

  if (!open) return null;

  const mergedErrors = { ...fieldErrors, ...clientErrors };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const nextErrors: Record<string, string> = {};

    const parsedAppId = Number(applicationId);
    if (!applicationId || Number.isNaN(parsedAppId)) {
      nextErrors.applicationId = 'Please select a job application';
    }
    if (!interviewDate) {
      nextErrors.interviewDate = 'Interview date and time is required';
    } else if (Number.isNaN(new Date(interviewDate).getTime())) {
      nextErrors.interviewDate = 'Please enter a valid date and time';
    }

    const parsedRound = Number(interviewRound);
    if (!interviewRound || Number.isNaN(parsedRound) || parsedRound < 1 || parsedRound > 20) {
      nextErrors.interviewRound = 'Round must be between 1 and 20';
    }

    if (meetingLink.trim() && !getSafeHttpUrl(meetingLink)) {
      nextErrors.meetingLink = 'Please enter a valid http:// or https:// URL';
    }

    if (Object.keys(nextErrors).length > 0) {
      setClientErrors(nextErrors);
      return;
    }

    setClientErrors({});
    const trimmedInterviewer = interviewerName.trim();
    const trimmedLink = meetingLink.trim();
    const trimmedNotes = notes.trim();

    void onSubmit({
      applicationId: parsedAppId,
      interviewDate: localDateTimeInputToIso(interviewDate),
      interviewType,
      interviewRound: parsedRound,
      interviewerName: trimmedInterviewer || null,
      meetingLink: trimmedLink || null,
      notes: trimmedNotes || null,
      outcome,
    });
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center overflow-y-auto bg-slate-900/50 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="interview-modal-title"
    >
      <div className="w-full max-w-xl rounded-lg border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <div className="mb-5 flex items-center justify-between border-b border-slate-200 pb-3 dark:border-slate-800">
          <h2
            id="interview-modal-title"
            className="text-lg font-semibold text-slate-900 dark:text-slate-100"
          >
            {isEditing ? 'Edit interview' : 'Schedule interview'}
          </h2>
          <button
            type="button"
            disabled={submitting}
            onClick={onClose}
            aria-label="Close modal"
            className="rounded p-1 text-slate-500 hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {error && (
          <div className="mb-4">
            <Alert variant="error" message={error} onDismiss={onDismissError} />
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label
              htmlFor="interview-applicationId"
              className="block text-sm font-medium text-slate-700 dark:text-slate-300"
            >
              Job application <span className="text-red-600">*</span>
            </label>
            <select
              id="interview-applicationId"
              value={applicationId}
              disabled={lockedApplicationId !== undefined}
              onChange={(e) => setApplicationId(e.target.value)}
              className={`${INPUT_CLASS} disabled:bg-slate-100 disabled:opacity-80 dark:disabled:bg-slate-900`}
            >
              <option value="">Select an application</option>
              {interview && !applications.some((app) => app.id === interview.applicationId) && (
                <option value={interview.applicationId}>
                  {interview.companyName} — {interview.jobTitle}
                </option>
              )}
              {applications.map((app) => (
                <option key={app.id} value={app.id}>
                  {app.companyName} — {app.jobTitle}
                </option>
              ))}
            </select>
            {mergedErrors.applicationId && (
              <p className="mt-1 text-xs text-red-600 dark:text-red-400">
                {mergedErrors.applicationId}
              </p>
            )}
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label
                htmlFor="interview-date"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                Date &amp; time <span className="text-red-600">*</span>
              </label>
              <input
                id="interview-date"
                type="datetime-local"
                required
                value={interviewDate}
                onChange={(e) => setInterviewDate(e.target.value)}
                className={INPUT_CLASS}
              />
              {mergedErrors.interviewDate && (
                <p className="mt-1 text-xs text-red-600 dark:text-red-400">
                  {mergedErrors.interviewDate}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="interview-type"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                Interview type <span className="text-red-600">*</span>
              </label>
              <select
                id="interview-type"
                value={interviewType}
                onChange={(e) => setInterviewType(e.target.value as InterviewType)}
                className={INPUT_CLASS}
              >
                {INTERVIEW_TYPE_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label
                htmlFor="interview-round"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                Round <span className="text-red-600">*</span>
              </label>
              <input
                id="interview-round"
                type="number"
                min={1}
                max={20}
                required
                value={interviewRound}
                onChange={(e) => setInterviewRound(e.target.value)}
                className={INPUT_CLASS}
              />
              {mergedErrors.interviewRound && (
                <p className="mt-1 text-xs text-red-600 dark:text-red-400">
                  {mergedErrors.interviewRound}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="interview-outcome"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                Outcome
              </label>
              <select
                id="interview-outcome"
                value={outcome}
                onChange={(e) => setOutcome(e.target.value as InterviewOutcome)}
                className={INPUT_CLASS}
              >
                {INTERVIEW_OUTCOME_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label
                htmlFor="interview-interviewer"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                Interviewer name
              </label>
              <input
                id="interview-interviewer"
                type="text"
                maxLength={150}
                value={interviewerName}
                onChange={(e) => setInterviewerName(e.target.value)}
                placeholder="e.g. Alex Rivera"
                className={INPUT_CLASS}
              />
            </div>

            <div>
              <label
                htmlFor="interview-link"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                Meeting link
              </label>
              <input
                id="interview-link"
                type="url"
                maxLength={500}
                value={meetingLink}
                onChange={(e) => setMeetingLink(e.target.value)}
                placeholder="https://meet.google.com/..."
                className={INPUT_CLASS}
              />
              {mergedErrors.meetingLink && (
                <p className="mt-1 text-xs text-red-600 dark:text-red-400">
                  {mergedErrors.meetingLink}
                </p>
              )}
            </div>
          </div>

          <div>
            <label
              htmlFor="interview-notes"
              className="block text-sm font-medium text-slate-700 dark:text-slate-300"
            >
              Notes
            </label>
            <textarea
              id="interview-notes"
              rows={3}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Topics covered, questions asked, or preparation notes..."
              className={INPUT_CLASS}
            />
          </div>

          <div className="flex justify-end gap-3 border-t border-slate-200 pt-4 dark:border-slate-800">
            <button
              type="button"
              disabled={submitting}
              onClick={onClose}
              className="rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
            >
              {submitting ? 'Saving...' : isEditing ? 'Save changes' : 'Schedule interview'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
