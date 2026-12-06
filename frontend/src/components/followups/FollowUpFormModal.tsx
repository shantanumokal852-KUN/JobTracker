import { useEffect, useState, type FormEvent } from 'react';
import { X } from 'lucide-react';
import type { JobApplication } from '../../types/application';
import type { FollowUp, FollowUpRequest } from '../../types/followUp';
import { getTodayIsoDate } from '../../utils/applicationLabels';
import { Alert } from '../ui/Alert';

interface FollowUpFormModalProps {
  open: boolean;
  followUp?: FollowUp | null;
  applications: JobApplication[];
  lockedApplicationId?: number;
  submitting: boolean;
  error: string | null;
  fieldErrors: Record<string, string>;
  onDismissError?: () => void;
  onClose: () => void;
  onSubmit: (payload: FollowUpRequest) => Promise<void> | void;
}

const INPUT_CLASS =
  'mt-1 block w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100';

function defaultFollowUpDate(): string {
  const d = new Date();
  d.setDate(d.getDate() + 3);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function FollowUpFormModal({
  open,
  followUp,
  applications,
  lockedApplicationId,
  submitting,
  error,
  fieldErrors,
  onDismissError,
  onClose,
  onSubmit,
}: FollowUpFormModalProps) {
  const isEditing = Boolean(followUp);

  const [applicationId, setApplicationId] = useState('');
  const [followUpDate, setFollowUpDate] = useState('');
  const [notes, setNotes] = useState('');
  const [clientErrors, setClientErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!open) return;

    if (followUp) {
      setApplicationId(String(followUp.applicationId));
      setFollowUpDate(followUp.followUpDate);
      setNotes(followUp.notes ?? '');
    } else {
      const defaultApp =
        lockedApplicationId ?? (applications.length > 0 ? applications[0].id : undefined);
      setApplicationId(defaultApp !== undefined ? String(defaultApp) : '');
      setFollowUpDate(defaultFollowUpDate() || getTodayIsoDate());
      setNotes('');
    }
    setClientErrors({});
  }, [open, followUp, lockedApplicationId, applications]);

  useEffect(() => {
    if (!open) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !submitting) onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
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
    if (!followUpDate) {
      nextErrors.followUpDate = 'Follow-up date is required';
    }

    if (Object.keys(nextErrors).length > 0) {
      setClientErrors(nextErrors);
      return;
    }

    setClientErrors({});
    void onSubmit({
      applicationId: parsedAppId,
      followUpDate,
      notes: notes.trim() || null,
    });
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="followup-modal-title"
    >
      <div className="w-full max-w-lg rounded-lg border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <div className="mb-5 flex items-center justify-between border-b border-slate-200 pb-3 dark:border-slate-800">
          <h2
            id="followup-modal-title"
            className="text-lg font-semibold text-slate-900 dark:text-slate-100"
          >
            {isEditing ? 'Edit follow-up' : 'Schedule follow-up'}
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
              htmlFor="followup-applicationId"
              className="block text-sm font-medium text-slate-700 dark:text-slate-300"
            >
              Job application <span className="text-red-600">*</span>
            </label>
            <select
              id="followup-applicationId"
              value={applicationId}
              disabled={lockedApplicationId !== undefined}
              onChange={(e) => setApplicationId(e.target.value)}
              className={`${INPUT_CLASS} disabled:bg-slate-100 disabled:opacity-80 dark:disabled:bg-slate-900`}
            >
              <option value="">Select an application</option>
              {followUp && !applications.some((app) => app.id === followUp.applicationId) && (
                <option value={followUp.applicationId}>
                  {followUp.companyName} — {followUp.jobTitle}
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

          <div>
            <label
              htmlFor="followup-date"
              className="block text-sm font-medium text-slate-700 dark:text-slate-300"
            >
              Follow-up date <span className="text-red-600">*</span>
            </label>
            <input
              id="followup-date"
              type="date"
              required
              value={followUpDate}
              onChange={(e) => setFollowUpDate(e.target.value)}
              className={INPUT_CLASS}
            />
            {mergedErrors.followUpDate && (
              <p className="mt-1 text-xs text-red-600 dark:text-red-400">
                {mergedErrors.followUpDate}
              </p>
            )}
          </div>

          <div>
            <label
              htmlFor="followup-notes"
              className="block text-sm font-medium text-slate-700 dark:text-slate-300"
            >
              Notes
            </label>
            <textarea
              id="followup-notes"
              rows={3}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="e.g. Check in with recruiter after technical screen..."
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
              {submitting ? 'Saving...' : isEditing ? 'Save changes' : 'Schedule follow-up'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
