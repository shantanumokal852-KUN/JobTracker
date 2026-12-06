import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, CalendarClock, ExternalLink, Pencil, Plus, Trash2 } from 'lucide-react';
import { StatusBadge } from '../components/applications/StatusBadge';
import { InterviewCard } from '../components/interviews/InterviewCard';
import { InterviewFormModal } from '../components/interviews/InterviewFormModal';
import { Alert } from '../components/ui/Alert';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { extractErrorMessage, extractFieldErrors } from '../services/api';
import { applicationService } from '../services/applicationService';
import { interviewService } from '../services/interviewService';
import type { ApplicationStatus, JobApplication } from '../types/application';
import type { Interview, InterviewOutcome, InterviewRequest } from '../types/interview';
import {
  APPLICATION_STATUS_OPTIONS,
  JOB_TYPE_LABELS,
  STATUS_LABELS,
  WORK_MODE_LABELS,
  formatDateTime,
  formatLocalDate,
  getSafeHttpUrl,
} from '../utils/applicationLabels';
import { INTERVIEW_OUTCOME_LABELS } from '../utils/interviewLabels';

export function ApplicationDetailsPage() {
  const { id } = useParams<{ id: string }>();
  const location = useLocation();
  const navigate = useNavigate();

  const initialSuccess =
    (location.state as { successMessage?: string } | null)?.successMessage ?? null;

  const [application, setApplication] = useState<JobApplication | null>(null);
  const [interviews, setInterviews] = useState<Interview[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(initialSuccess);
  const [updatingStatus, setUpdatingStatus] = useState(false);

  const [deleteOpen, setDeleteOpen] = useState(false);
  const [deleting, setDeleting] = useState(false);

  const [interviewModalOpen, setInterviewModalOpen] = useState(false);
  const [editingInterview, setEditingInterview] = useState<Interview | null>(null);
  const [interviewSubmitting, setInterviewSubmitting] = useState(false);
  const [interviewModalError, setInterviewModalError] = useState<string | null>(null);
  const [interviewFieldErrors, setInterviewFieldErrors] = useState<Record<string, string>>({});
  const [updatingOutcomeId, setUpdatingOutcomeId] = useState<number | null>(null);
  const [deleteInterviewTarget, setDeleteInterviewTarget] = useState<Interview | null>(null);
  const [deletingInterview, setDeletingInterview] = useState(false);

  const loadDetails = useCallback(async () => {
    if (!id) {
      setError('Invalid application identifier.');
      setLoading(false);
      return;
    }

    setLoading(true);
    setError(null);
    try {
      const app = await applicationService.getById(id);
      const linkedInterviews = await interviewService.list({ applicationId: app.id });
      setApplication(app);
      setInterviews(linkedInterviews);
    } catch (err) {
      setError(extractErrorMessage(err, 'Unable to load job application.'));
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void loadDetails();
  }, [loadDetails]);

  const refreshInterviews = async (applicationId: number) => {
    const linked = await interviewService.list({ applicationId });
    setInterviews(linked);
  };

  const handleStatusChange = async (nextStatus: ApplicationStatus) => {
    if (!application || application.status === nextStatus) return;
    setUpdatingStatus(true);
    setError(null);
    try {
      const updated = await applicationService.updateStatus(application.id, nextStatus);
      setApplication(updated);
      setSuccessMessage(`Status updated to ${STATUS_LABELS[nextStatus]}.`);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to update status.'));
    } finally {
      setUpdatingStatus(false);
    }
  };

  const handleDelete = async () => {
    if (!application) return;
    setDeleting(true);
    setError(null);
    try {
      await applicationService.remove(application.id);
      navigate('/applications', {
        replace: true,
        state: {
          successMessage: `Deleted application for ${application.jobTitle} at ${application.companyName}.`,
        },
      });
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to delete application.'));
      setDeleting(false);
      setDeleteOpen(false);
    }
  };

  const handleSaveInterview = async (payload: InterviewRequest) => {
    if (!application) return;
    setInterviewSubmitting(true);
    setInterviewModalError(null);
    setInterviewFieldErrors({});
    try {
      if (editingInterview) {
        await interviewService.update(editingInterview.id, payload);
        setSuccessMessage('Interview updated successfully.');
      } else {
        await interviewService.create(payload);
        setSuccessMessage('Interview scheduled successfully.');
      }
      setInterviewModalOpen(false);
      await refreshInterviews(application.id);
    } catch (err) {
      setInterviewModalError(extractErrorMessage(err, 'Failed to save interview.'));
      setInterviewFieldErrors(extractFieldErrors(err));
    } finally {
      setInterviewSubmitting(false);
    }
  };

  const handleInterviewOutcomeChange = async (
    interview: Interview,
    nextOutcome: InterviewOutcome
  ) => {
    if (!application || interview.outcome === nextOutcome) return;
    setUpdatingOutcomeId(interview.id);
    setError(null);
    try {
      await interviewService.updateOutcome(interview.id, nextOutcome);
      setSuccessMessage(
        `Updated Round ${interview.interviewRound} outcome to ${INTERVIEW_OUTCOME_LABELS[nextOutcome]}.`
      );
      await refreshInterviews(application.id);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to update interview outcome.'));
    } finally {
      setUpdatingOutcomeId(null);
    }
  };

  const handleConfirmDeleteInterview = async () => {
    if (!application || !deleteInterviewTarget) return;
    setDeletingInterview(true);
    setError(null);
    try {
      await interviewService.remove(deleteInterviewTarget.id);
      setDeleteInterviewTarget(null);
      setSuccessMessage('Interview deleted.');
      await refreshInterviews(application.id);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to delete interview.'));
    } finally {
      setDeletingInterview(false);
    }
  };

  if (loading) {
    return <LoadingSpinner label="Loading application details..." />;
  }

  if (!application) {
    return (
      <div className="space-y-4">
        <Link
          to="/applications"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to applications</span>
        </Link>
        <Alert variant="error" message={error || 'Job application not found.'} />
      </div>
    );
  }

  const safeJobUrl = getSafeHttpUrl(application.jobUrl);

  return (
    <div className="space-y-6">
      <div>
        <Link
          to="/applications"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to applications</span>
        </Link>
      </div>

      {successMessage && (
        <Alert
          variant="success"
          message={successMessage}
          onDismiss={() => setSuccessMessage(null)}
        />
      )}

      {error && (
        <Alert variant="error" message={error} onDismiss={() => setError(null)} />
      )}

      <section className="rounded-lg border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
          <div>
            <div className="flex flex-wrap items-center gap-2.5">
              <h1 className="text-2xl font-semibold tracking-tight text-slate-900 dark:text-slate-100">
                {application.jobTitle}
              </h1>
              <StatusBadge status={application.status} />
            </div>
            <p className="mt-1 text-base text-slate-600 dark:text-slate-400">
              {application.companyName}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <select
              aria-label="Update application status"
              value={application.status}
              disabled={updatingStatus}
              onChange={(e) => void handleStatusChange(e.target.value as ApplicationStatus)}
              className="rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 disabled:opacity-60 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
            >
              {APPLICATION_STATUS_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>

            <Link
              to={`/applications/${application.id}/edit`}
              className="inline-flex items-center gap-1.5 rounded-md border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
            >
              <Pencil className="h-4 w-4" />
              <span>Edit</span>
            </Link>

            <button
              type="button"
              onClick={() => setDeleteOpen(true)}
              className="inline-flex items-center gap-1.5 rounded-md border border-red-200 bg-white px-3 py-2 text-sm font-medium text-red-600 hover:bg-red-50 dark:border-red-900/60 dark:bg-slate-900 dark:text-red-400 dark:hover:bg-red-950/40"
            >
              <Trash2 className="h-4 w-4" />
              <span>Delete</span>
            </button>
          </div>
        </div>

        <dl className="mt-6 grid gap-5 border-t border-slate-200 pt-6 dark:border-slate-800 sm:grid-cols-2 lg:grid-cols-3">
          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Application date
            </dt>
            <dd className="mt-1 text-sm text-slate-900 dark:text-slate-100">
              {formatLocalDate(application.applicationDate)}
            </dd>
          </div>

          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Location
            </dt>
            <dd className="mt-1 text-sm text-slate-900 dark:text-slate-100">
              {application.location || '—'}
            </dd>
          </div>

          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Work mode
            </dt>
            <dd className="mt-1 text-sm text-slate-900 dark:text-slate-100">
              {application.workMode ? WORK_MODE_LABELS[application.workMode] : '—'}
            </dd>
          </div>

          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Job type
            </dt>
            <dd className="mt-1 text-sm text-slate-900 dark:text-slate-100">
              {application.jobType ? JOB_TYPE_LABELS[application.jobType] : '—'}
            </dd>
          </div>

          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Salary range
            </dt>
            <dd className="mt-1 text-sm text-slate-900 dark:text-slate-100">
              {application.salaryRange || '—'}
            </dd>
          </div>

          <div>
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Source
            </dt>
            <dd className="mt-1 text-sm text-slate-900 dark:text-slate-100">
              {application.source || '—'}
            </dd>
          </div>

          <div className="sm:col-span-2 lg:col-span-3">
            <dt className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
              Job posting URL
            </dt>
            <dd className="mt-1 text-sm">
              {safeJobUrl ? (
                <a
                  href={safeJobUrl}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1.5 break-all text-indigo-600 hover:underline dark:text-indigo-400"
                >
                  <span>{safeJobUrl}</span>
                  <ExternalLink className="h-3.5 w-3.5 shrink-0" />
                </a>
              ) : (
                <span className="text-slate-500 dark:text-slate-400">
                  {application.jobUrl || '—'}
                </span>
              )}
            </dd>
          </div>
        </dl>
      </section>

      <div className="grid gap-6 lg:grid-cols-2">
        <section className="rounded-lg border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            Job description
          </h2>
          {application.jobDescription ? (
            <p className="mt-3 whitespace-pre-wrap text-sm leading-relaxed text-slate-700 dark:text-slate-300">
              {application.jobDescription}
            </p>
          ) : (
            <p className="mt-3 text-sm text-slate-500 dark:text-slate-400">
              No job description recorded.
            </p>
          )}
        </section>

        <section className="rounded-lg border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
          <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">Notes</h2>
          {application.notes ? (
            <p className="mt-3 whitespace-pre-wrap text-sm leading-relaxed text-slate-700 dark:text-slate-300">
              {application.notes}
            </p>
          ) : (
            <p className="mt-3 text-sm text-slate-500 dark:text-slate-400">
              No notes recorded yet.
            </p>
          )}
        </section>
      </div>

      <section className="space-y-4">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-2">
            <CalendarClock className="h-5 w-5 text-slate-500 dark:text-slate-400" />
            <h2 className="text-lg font-semibold text-slate-900 dark:text-slate-100">
              Interviews ({interviews.length})
            </h2>
          </div>

          <button
            type="button"
            onClick={() => {
              setEditingInterview(null);
              setInterviewModalError(null);
              setInterviewFieldErrors({});
              setInterviewModalOpen(true);
            }}
            className="inline-flex items-center gap-1.5 rounded-md bg-indigo-600 px-3.5 py-2 text-sm font-medium text-white hover:bg-indigo-700"
          >
            <Plus className="h-4 w-4" />
            <span>Schedule interview</span>
          </button>
        </div>

        {interviews.length === 0 ? (
          <div className="rounded-lg border border-dashed border-slate-300 bg-white p-6 text-center dark:border-slate-700 dark:bg-slate-900">
            <p className="text-sm text-slate-600 dark:text-slate-400">
              No interviews scheduled for this application yet.
            </p>
          </div>
        ) : (
          <div className="space-y-3">
            {interviews.map((interview) => (
              <InterviewCard
                key={interview.id}
                interview={interview}
                showApplicationLink={false}
                updatingOutcome={updatingOutcomeId === interview.id}
                onOutcomeChange={(item, next) => void handleInterviewOutcomeChange(item, next)}
                onEdit={(item) => {
                  setEditingInterview(item);
                  setInterviewModalError(null);
                  setInterviewFieldErrors({});
                  setInterviewModalOpen(true);
                }}
                onDelete={setDeleteInterviewTarget}
              />
            ))}
          </div>
        )}
      </section>

      <section className="rounded-lg border border-slate-200 bg-white px-6 py-4 text-xs text-slate-500 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-400">
        <div className="flex flex-wrap gap-x-6 gap-y-1">
          <span>Created: {formatDateTime(application.createdAt)}</span>
          <span>Last updated: {formatDateTime(application.updatedAt)}</span>
        </div>
      </section>

      <ConfirmDialog
        open={deleteOpen}
        title="Delete application"
        message={`Are you sure you want to delete your application for ${application.jobTitle} at ${application.companyName}? This action cannot be undone.`}
        confirmLabel="Delete"
        loading={deleting}
        onConfirm={() => void handleDelete()}
        onCancel={() => {
          if (!deleting) setDeleteOpen(false);
        }}
      />

      <InterviewFormModal
        open={interviewModalOpen}
        interview={editingInterview}
        applications={[application]}
        lockedApplicationId={application.id}
        submitting={interviewSubmitting}
        error={interviewModalError}
        fieldErrors={interviewFieldErrors}
        onDismissError={() => setInterviewModalError(null)}
        onClose={() => {
          if (!interviewSubmitting) setInterviewModalOpen(false);
        }}
        onSubmit={handleSaveInterview}
      />

      <ConfirmDialog
        open={Boolean(deleteInterviewTarget)}
        title="Delete interview"
        message={
          deleteInterviewTarget
            ? `Are you sure you want to delete Round ${deleteInterviewTarget.interviewRound} for ${application.jobTitle} at ${application.companyName}?`
            : ''
        }
        confirmLabel="Delete"
        loading={deletingInterview}
        onConfirm={() => void handleConfirmDeleteInterview()}
        onCancel={() => {
          if (!deletingInterview) setDeleteInterviewTarget(null);
        }}
      />
    </div>
  );
}
