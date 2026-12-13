import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertTriangle,
  BellRing,
  Calendar,
  Check,
  Pencil,
  Plus,
  RotateCcw,
  Search,
  Trash2,
  X,
} from 'lucide-react';
import { FollowUpFormModal } from '../components/followups/FollowUpFormModal';
import { Alert } from '../components/ui/Alert';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { EmptyState } from '../components/ui/EmptyState';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { PageHeader } from '../components/ui/PageHeader';
import { extractErrorMessage, extractFieldErrors } from '../services/api';
import { applicationService } from '../services/applicationService';
import { followUpService } from '../services/followUpService';
import type { JobApplication } from '../types/application';
import type { FollowUp, FollowUpFilter, FollowUpRequest } from '../types/followUp';
import { formatLocalDate, getTodayIsoDate } from '../utils/applicationLabels';

const FILTER_TABS: { value: FollowUpFilter; label: string }[] = [
  { value: 'all', label: 'All' },
  { value: 'overdue', label: 'Overdue' },
  { value: 'upcoming', label: 'Upcoming' },
  { value: 'completed', label: 'Completed' },
];

export function FollowUpsPage() {
  const [filter, setFilter] = useState<FollowUpFilter>('all');
  const [searchQuery, setSearchQuery] = useState('');

  const [followUps, setFollowUps] = useState<FollowUp[]>([]);
  const [applications, setApplications] = useState<JobApplication[]>([]);
  const [totalApplications, setTotalApplications] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [togglingId, setTogglingId] = useState<number | null>(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingFollowUp, setEditingFollowUp] = useState<FollowUp | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);
  const [modalFieldErrors, setModalFieldErrors] = useState<Record<string, string>>({});

  const [deleteTarget, setDeleteTarget] = useState<FollowUp | null>(null);
  const [deleting, setDeleting] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [followUpList, appsPage] = await Promise.all([
        followUpService.list({ filter }),
        applicationService.list({ page: 0, size: 100, sortDir: 'desc' }),
      ]);
      setFollowUps(followUpList);
      setApplications(appsPage.content);
      setTotalApplications(appsPage.totalElements);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load follow-ups.'));
    } finally {
      setLoading(false);
    }
  }, [filter]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const filteredFollowUps = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return followUps;
    return followUps.filter(
      (item) =>
        item.companyName.toLowerCase().includes(q) ||
        item.jobTitle.toLowerCase().includes(q) ||
        (item.notes && item.notes.toLowerCase().includes(q))
    );
  }, [followUps, searchQuery]);

  const overdueCount = useMemo(
    () => followUps.filter((item) => item.overdue).length,
    [followUps]
  );

  const todayIso = getTodayIsoDate();

  const openCreateModal = () => {
    setEditingFollowUp(null);
    setModalError(null);
    setModalFieldErrors({});
    setModalOpen(true);
  };

  const openEditModal = (item: FollowUp) => {
    setEditingFollowUp(item);
    setModalError(null);
    setModalFieldErrors({});
    setModalOpen(true);
  };

  const handleSaveFollowUp = async (payload: FollowUpRequest) => {
    setSubmitting(true);
    setModalError(null);
    setModalFieldErrors({});
    try {
      if (editingFollowUp) {
        await followUpService.update(editingFollowUp.id, payload);
        setSuccessMessage('Follow-up updated.');
      } else {
        await followUpService.create(payload);
        setSuccessMessage('Follow-up scheduled.');
      }
      setModalOpen(false);
      await loadData();
    } catch (err) {
      setModalError(extractErrorMessage(err, 'Failed to save follow-up.'));
      setModalFieldErrors(extractFieldErrors(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleToggleCompleted = async (item: FollowUp) => {
    setTogglingId(item.id);
    setError(null);
    try {
      const nextCompleted = !item.completed;
      await followUpService.updateCompletion(item.id, nextCompleted);
      setSuccessMessage(
        nextCompleted
          ? `Marked follow-up for ${item.companyName} as completed.`
          : `Reopened follow-up for ${item.companyName}.`
      );
      await loadData();
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to update follow-up status.'));
    } finally {
      setTogglingId(null);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    try {
      await followUpService.remove(deleteTarget.id);
      setDeleteTarget(null);
      setSuccessMessage('Follow-up deleted.');
      await loadData();
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to delete follow-up.'));
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div>
      <PageHeader
        title="Follow-ups"
        description="Track company follow-up reminders, spot overdue items, and mark them completed."
        actions={
          <button
            type="button"
            disabled={applications.length === 0 && !loading}
            onClick={openCreateModal}
            className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
          >
            <Plus className="h-4 w-4" />
            <span>Add follow-up</span>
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
            message="Add a job application first before scheduling a follow-up."
          />
        </div>
      )}

      {!loading && filter !== 'completed' && overdueCount > 0 && (
        <div className="mb-5 flex items-center justify-between gap-3 rounded-lg border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800 dark:border-amber-900/60 dark:bg-amber-950/40 dark:text-amber-300">
          <div className="flex items-center gap-2.5">
            <AlertTriangle className="h-4 w-4 shrink-0" />
            <span>
              You have <strong>{overdueCount}</strong> overdue{' '}
              {overdueCount === 1 ? 'follow-up' : 'follow-ups'}.
            </span>
          </div>
          {filter !== 'overdue' && (
            <button
              type="button"
              onClick={() => setFilter('overdue')}
              className="text-xs font-semibold underline hover:no-underline"
            >
              View overdue
            </button>
          )}
        </div>
      )}

      <div className="mb-5 flex flex-col gap-3 rounded-lg border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 sm:flex-row sm:items-center sm:justify-between">
        <div className="inline-flex rounded-md border border-slate-200 bg-slate-50 p-1 dark:border-slate-800 dark:bg-slate-950">
          {FILTER_TABS.map((tab) => (
            <button
              key={tab.value}
              type="button"
              onClick={() => setFilter(tab.value)}
              className={`rounded px-3 py-1.5 text-xs font-medium transition-colors ${
                filter === tab.value
                  ? 'bg-white text-slate-900 shadow-sm dark:bg-slate-800 dark:text-slate-100'
                  : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100'
              }`}
            >
              {tab.label}
            </button>
          ))}
        </div>

        <div className="relative w-full sm:w-72">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search company, role, notes..."
            aria-label="Search follow-ups"
            className="block w-full rounded-md border border-slate-300 bg-white py-2 pl-9 pr-8 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
          {searchQuery && (
            <button
              type="button"
              onClick={() => setSearchQuery('')}
              aria-label="Clear search"
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200"
            >
              <X className="h-4 w-4" />
            </button>
          )}
        </div>
      </div>

      {loading ? (
        <LoadingSpinner label="Loading follow-ups..." />
      ) : filteredFollowUps.length === 0 ? (
        applications.length === 0 ? (
          <EmptyState
            icon={<BellRing className="h-5 w-5" />}
            title="No applications yet"
            description="Create a job application first, then add follow-up reminders to stay top of mind with recruiters."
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
            title="No matching follow-ups"
            description="No follow-ups in this view match your search query."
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
            icon={<BellRing className="h-5 w-5" />}
            title={
              filter === 'overdue'
                ? 'No overdue follow-ups'
                : filter === 'completed'
                  ? 'No completed follow-ups yet'
                  : 'No follow-ups scheduled'
            }
            description={
              filter === 'overdue'
                ? 'You are all caught up on your follow-ups.'
                : 'Schedule a follow-up date to remind yourself to reach out after applying or interviewing.'
            }
            action={
              filter !== 'overdue' ? (
                <button
                  type="button"
                  onClick={openCreateModal}
                  className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
                >
                  <Plus className="h-4 w-4" />
                  <span>Add follow-up</span>
                </button>
              ) : undefined
            }
          />
        )
      ) : (
        <div className="space-y-3">
          {filteredFollowUps.map((item) => {
            const isDueToday = !item.completed && item.followUpDate === todayIso;
            return (
              <div
                key={item.id}
                className="rounded-lg border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900"
              >
                <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      {item.completed ? (
                        <span className="inline-flex items-center rounded bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-300">
                          Completed
                        </span>
                      ) : item.overdue ? (
                        <span className="inline-flex items-center rounded bg-red-50 px-2 py-0.5 text-xs font-medium text-red-700 dark:bg-red-950/60 dark:text-red-300">
                          Overdue
                        </span>
                      ) : isDueToday ? (
                        <span className="inline-flex items-center rounded bg-amber-50 px-2 py-0.5 text-xs font-medium text-amber-700 dark:bg-amber-950/60 dark:text-amber-300">
                          Due today
                        </span>
                      ) : (
                        <span className="inline-flex items-center rounded bg-blue-50 px-2 py-0.5 text-xs font-medium text-blue-700 dark:bg-blue-950/60 dark:text-blue-300">
                          Scheduled
                        </span>
                      )}

                      <span className="inline-flex items-center gap-1 text-xs text-slate-500 dark:text-slate-400">
                        <Calendar className="h-3.5 w-3.5" />
                        {formatLocalDate(item.followUpDate)}
                      </span>
                    </div>

                    <div className="mt-2">
                      <Link
                        to={`/applications/${item.applicationId}`}
                        className={`text-base font-semibold hover:text-indigo-600 dark:hover:text-indigo-400 ${
                          item.completed
                            ? 'text-slate-500 line-through dark:text-slate-400'
                            : 'text-slate-900 dark:text-slate-100'
                        }`}
                      >
                        {item.companyName} — {item.jobTitle}
                      </Link>
                    </div>

                    {item.notes && (
                      <p className="mt-2 whitespace-pre-wrap text-sm text-slate-600 dark:text-slate-300">
                        {item.notes}
                      </p>
                    )}
                  </div>

                  <div className="flex shrink-0 flex-wrap items-center gap-2">
                    <button
                      type="button"
                      disabled={togglingId === item.id}
                      onClick={() => void handleToggleCompleted(item)}
                      className={`inline-flex items-center gap-1.5 rounded-md border px-3 py-1.5 text-xs font-medium disabled:opacity-50 ${
                        item.completed
                          ? 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800'
                          : 'border-emerald-200 bg-emerald-50 text-emerald-700 hover:bg-emerald-100 dark:border-emerald-900/60 dark:bg-emerald-950/50 dark:text-emerald-300 dark:hover:bg-emerald-950'
                      }`}
                    >
                      {item.completed ? (
                        <>
                          <RotateCcw className="h-3.5 w-3.5" />
                          <span>Reopen</span>
                        </>
                      ) : (
                        <>
                          <Check className="h-3.5 w-3.5" />
                          <span>Mark completed</span>
                        </>
                      )}
                    </button>

                    <button
                      type="button"
                      onClick={() => openEditModal(item)}
                      title="Edit follow-up"
                      className="rounded-md border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50 hover:text-slate-900 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800 dark:hover:text-slate-100"
                    >
                      <Pencil className="h-4 w-4" />
                    </button>

                    <button
                      type="button"
                      onClick={() => setDeleteTarget(item)}
                      title="Delete follow-up"
                      className="rounded-md border border-slate-200 p-1.5 text-slate-600 hover:border-red-200 hover:bg-red-50 hover:text-red-600 dark:border-slate-700 dark:text-slate-300 dark:hover:border-red-900/60 dark:hover:bg-red-950/40 dark:hover:text-red-400"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      <FollowUpFormModal
        open={modalOpen}
        followUp={editingFollowUp}
        applications={applications}
        totalApplications={totalApplications}
        submitting={submitting}
        error={modalError}
        fieldErrors={modalFieldErrors}
        onDismissError={() => setModalError(null)}
        onClose={() => {
          if (!submitting) setModalOpen(false);
        }}
        onSubmit={handleSaveFollowUp}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete follow-up"
        message={
          deleteTarget
            ? `Are you sure you want to delete this follow-up for ${deleteTarget.companyName}?`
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
