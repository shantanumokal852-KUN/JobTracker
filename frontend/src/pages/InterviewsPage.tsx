import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarClock, Plus, Search, X } from 'lucide-react';
import { InterviewCard } from '../components/interviews/InterviewCard';
import { InterviewFormModal } from '../components/interviews/InterviewFormModal';
import { Alert } from '../components/ui/Alert';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { EmptyState } from '../components/ui/EmptyState';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { PageHeader } from '../components/ui/PageHeader';
import { extractErrorMessage, extractFieldErrors } from '../services/api';
import { applicationService } from '../services/applicationService';
import { interviewService } from '../services/interviewService';
import type { JobApplication } from '../types/application';
import type {
  Interview,
  InterviewFilter,
  InterviewOutcome,
  InterviewRequest,
} from '../types/interview';
import { INTERVIEW_OUTCOME_LABELS } from '../utils/interviewLabels';

const FILTER_TABS: { value: InterviewFilter; label: string }[] = [
  { value: 'upcoming', label: 'Upcoming' },
  { value: 'completed', label: 'Completed & Past' },
  { value: 'all', label: 'All' },
];

export function InterviewsPage() {
  const [filter, setFilter] = useState<InterviewFilter>('upcoming');
  const [searchQuery, setSearchQuery] = useState('');

  const [interviews, setInterviews] = useState<Interview[]>([]);
  const [applications, setApplications] = useState<JobApplication[]>([]);
  const [totalApplications, setTotalApplications] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [updatingOutcomeId, setUpdatingOutcomeId] = useState<number | null>(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingInterview, setEditingInterview] = useState<Interview | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);
  const [modalFieldErrors, setModalFieldErrors] = useState<Record<string, string>>({});

  const [deleteTarget, setDeleteTarget] = useState<Interview | null>(null);
  const [deleting, setDeleting] = useState(false);

  const fetchData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [interviewList, appsPage] = await Promise.all([
        interviewService.list({ filter }),
        applicationService.list({ page: 0, size: 100, sortDir: 'desc' }),
      ]);
      setInterviews(interviewList);
      setApplications(appsPage.content);
      setTotalApplications(appsPage.totalElements);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load interviews.'));
    } finally {
      setLoading(false);
    }
  }, [filter]);

  useEffect(() => {
    void fetchData();
  }, [fetchData]);

  const filteredInterviews = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return interviews;
    return interviews.filter(
      (item) =>
        item.companyName.toLowerCase().includes(q) ||
        item.jobTitle.toLowerCase().includes(q) ||
        (item.interviewerName && item.interviewerName.toLowerCase().includes(q))
    );
  }, [interviews, searchQuery]);

  const openScheduleModal = () => {
    setEditingInterview(null);
    setModalError(null);
    setModalFieldErrors({});
    setModalOpen(true);
  };

  const openEditModal = (interview: Interview) => {
    setEditingInterview(interview);
    setModalError(null);
    setModalFieldErrors({});
    setModalOpen(true);
  };

  const handleSaveInterview = async (payload: InterviewRequest) => {
    setSubmitting(true);
    setModalError(null);
    setModalFieldErrors({});
    try {
      if (editingInterview) {
        await interviewService.update(editingInterview.id, payload);
        setSuccessMessage('Interview updated successfully.');
      } else {
        await interviewService.create(payload);
        setSuccessMessage('Interview scheduled successfully.');
      }
      setModalOpen(false);
      await fetchData();
    } catch (err) {
      setModalError(extractErrorMessage(err, 'Failed to save interview.'));
      setModalFieldErrors(extractFieldErrors(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleOutcomeChange = async (interview: Interview, nextOutcome: InterviewOutcome) => {
    if (interview.outcome === nextOutcome) return;
    setUpdatingOutcomeId(interview.id);
    setError(null);
    try {
      await interviewService.updateOutcome(interview.id, nextOutcome);
      setSuccessMessage(
        `Marked Round ${interview.interviewRound} at ${interview.companyName} as ${INTERVIEW_OUTCOME_LABELS[nextOutcome]}.`
      );
      await fetchData();
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to update interview outcome.'));
    } finally {
      setUpdatingOutcomeId(null);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    try {
      await interviewService.remove(deleteTarget.id);
      setDeleteTarget(null);
      setSuccessMessage('Interview deleted.');
      await fetchData();
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to delete interview.'));
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div>
      <PageHeader
        title="Interviews"
        description="Manage upcoming rounds, review past interviews, and record notes and outcomes."
        actions={
          <button
            type="button"
            disabled={applications.length === 0 && !loading}
            onClick={openScheduleModal}
            className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            <Plus className="h-4 w-4" />
            <span>Schedule interview</span>
          </button>
        }
      />

      {successMessage && (
        <div className="mb-4">
          <Alert
            variant="success"
            message={successMessage}
            onDismiss={() => setSuccessMessage(null)}
          />
        </div>
      )}

      {error && (
        <div className="mb-4">
          <Alert variant="error" message={error} onDismiss={() => setError(null)} />
        </div>
      )}

      {!loading && applications.length === 0 && (
        <div className="mb-5">
          <Alert
            variant="info"
            message="Add at least one job application before scheduling an interview."
          />
        </div>
      )}

      <div className="mb-5 flex flex-col gap-3 rounded-lg border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 sm:flex-row sm:items-center sm:justify-between">
        <div className="inline-flex rounded-md border border-slate-200 bg-slate-50 p-1 dark:border-slate-800 dark:bg-slate-950">
          {FILTER_TABS.map((tab) => {
            const active = filter === tab.value;
            return (
              <button
                key={tab.value}
                type="button"
                onClick={() => setFilter(tab.value)}
                className={`rounded px-3 py-1.5 text-xs font-medium transition-colors ${
                  active
                    ? 'bg-white text-slate-900 shadow-sm dark:bg-slate-800 dark:text-slate-100'
                    : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100'
                }`}
              >
                {tab.label}
              </button>
            );
          })}
        </div>

        <div className="relative w-full sm:w-72">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Filter by company, role, interviewer..."
            aria-label="Filter interviews"
            className="block w-full rounded-md border border-slate-300 bg-white py-2 pl-9 pr-8 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
          {searchQuery && (
            <button
              type="button"
              onClick={() => setSearchQuery('')}
              aria-label="Clear filter"
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200"
            >
              <X className="h-4 w-4" />
            </button>
          )}
        </div>
      </div>

      {loading ? (
        <LoadingSpinner label="Loading interviews..." />
      ) : filteredInterviews.length === 0 ? (
        applications.length === 0 ? (
          <EmptyState
            icon={<CalendarClock className="h-5 w-5" />}
            title="No applications to link interviews to"
            description="Create a job application first, then schedule your phone screens, technical rounds, and final interviews."
            action={
              <Link
                to="/applications/new"
                className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
              >
                <Plus className="h-4 w-4" />
                <span>Add application</span>
              </Link>
            }
          />
        ) : searchQuery.trim() ? (
          <EmptyState
            icon={<Search className="h-5 w-5" />}
            title="No matching interviews"
            description="No interviews in this view match your search query."
            action={
              <button
                type="button"
                onClick={() => setSearchQuery('')}
                className="rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
              >
                Clear search
              </button>
            }
          />
        ) : (
          <EmptyState
            icon={<CalendarClock className="h-5 w-5" />}
            title={
              filter === 'upcoming'
                ? 'No upcoming interviews'
                : filter === 'completed'
                  ? 'No completed or past interviews'
                  : 'No interviews scheduled yet'
            }
            description={
              filter === 'upcoming'
                ? 'Schedule an interview round to keep track of dates, meeting links, and prep notes.'
                : 'Interviews will appear here once scheduled or completed.'
            }
            action={
              <button
                type="button"
                onClick={openScheduleModal}
                className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
              >
                <Plus className="h-4 w-4" />
                <span>Schedule interview</span>
              </button>
            }
          />
        )
      ) : (
        <div className="space-y-4">
          {filteredInterviews.map((interview) => (
            <InterviewCard
              key={interview.id}
              interview={interview}
              updatingOutcome={updatingOutcomeId === interview.id}
              onOutcomeChange={(item, nextOutcome) => void handleOutcomeChange(item, nextOutcome)}
              onEdit={openEditModal}
              onDelete={setDeleteTarget}
            />
          ))}
        </div>
      )}

      <InterviewFormModal
        open={modalOpen}
        interview={editingInterview}
        applications={applications}
        totalApplications={totalApplications}
        submitting={submitting}
        error={modalError}
        fieldErrors={modalFieldErrors}
        onDismissError={() => setModalError(null)}
        onClose={() => {
          if (!submitting) setModalOpen(false);
        }}
        onSubmit={handleSaveInterview}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete interview"
        message={
          deleteTarget
            ? `Are you sure you want to delete Round ${deleteTarget.interviewRound} for ${deleteTarget.jobTitle} at ${deleteTarget.companyName}?`
            : ''
        }
        confirmLabel="Delete"
        loading={deleting}
        onConfirm={() => void handleConfirmDelete()}
        onCancel={() => {
          if (!deleting) setDeleteTarget(null);
        }}
      />
    </div>
  );
}
