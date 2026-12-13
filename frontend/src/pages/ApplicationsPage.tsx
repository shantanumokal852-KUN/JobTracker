import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import {
  ArrowUpDown,
  Briefcase,
  Eye,
  Pencil,
  Plus,
  Search,
  Trash2,
  X,
} from 'lucide-react';
import { StatusBadge } from '../components/applications/StatusBadge';
import { Alert } from '../components/ui/Alert';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { EmptyState } from '../components/ui/EmptyState';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { PageHeader } from '../components/ui/PageHeader';
import { extractErrorMessage } from '../services/api';
import { applicationService } from '../services/applicationService';
import type {
  ApplicationStatus,
  JobApplication,
  PagedResponse,
} from '../types/application';
import {
  APPLICATION_STATUS_OPTIONS,
  WORK_MODE_LABELS,
  formatApplicationStatusUpdatedMessage,
  formatLocalDate,
} from '../utils/applicationLabels';
import {
  buildApplicationQueryParams,
  parseApplicationQueryParams,
  type ApplicationListFilterState,
} from '../utils/applicationQueryParams';

const PAGE_SIZE = 10;

export function ApplicationsPage() {
  const location = useLocation();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();

  const urlFilters = useMemo(() => parseApplicationQueryParams(searchParams), [searchParams]);
  const [searchInput, setSearchInput] = useState(urlFilters.search);

  const [data, setData] = useState<PagedResponse<JobApplication> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(
    () => (location.state as { successMessage?: string } | null)?.successMessage ?? null
  );
  const [updatingStatusId, setUpdatingStatusId] = useState<number | null>(null);

  const [deleteTarget, setDeleteTarget] = useState<JobApplication | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    const state = location.state as { successMessage?: string } | null;
    if (state?.successMessage) {
      setSuccessMessage(state.successMessage);
      navigate(`${location.pathname}${location.search}`, { replace: true, state: null });
    }
  }, [location.pathname, location.search, location.state, navigate]);

  useEffect(() => {
    setSearchInput(urlFilters.search);
  }, [urlFilters.search]);

  const updateUrlFilters = useCallback(
    (patch: Partial<ApplicationListFilterState>, replace = true) => {
      const next: ApplicationListFilterState = {
        ...urlFilters,
        ...patch,
      };
      setSearchParams(buildApplicationQueryParams(next), { replace });
    },
    [setSearchParams, urlFilters]
  );

  useEffect(() => {
    const trimmed = searchInput.trim();
    if (trimmed === urlFilters.search) {
      return;
    }
    const timer = window.setTimeout(() => {
      updateUrlFilters({ search: trimmed, page: 0 }, true);
    }, 300);
    return () => window.clearTimeout(timer);
  }, [searchInput, urlFilters.search, updateUrlFilters]);

  const fetchApplications = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await applicationService.list({
        status: urlFilters.status,
        search: urlFilters.search,
        page: urlFilters.page,
        size: PAGE_SIZE,
        sortDir: urlFilters.sortDir,
      });
      setData(result);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load applications.'));
    } finally {
      setLoading(false);
    }
  }, [urlFilters.status, urlFilters.search, urlFilters.page, urlFilters.sortDir]);

  useEffect(() => {
    void fetchApplications();
  }, [fetchApplications]);

  const handleStatusFilterChange = (nextStatus: ApplicationStatus | '') => {
    updateUrlFilters({ status: nextStatus, page: 0 }, true);
  };

  const handleSortDirToggle = () => {
    updateUrlFilters({ sortDir: urlFilters.sortDir === 'desc' ? 'asc' : 'desc', page: 0 }, true);
  };

  const handleClearFilters = () => {
    setSearchInput('');
    setSearchParams(new URLSearchParams(), { replace: true });
  };

  const handleInlineStatusChange = async (app: JobApplication, nextStatus: ApplicationStatus) => {
    if (app.status === nextStatus) return;
    setUpdatingStatusId(app.id);
    setError(null);
    try {
      const updated = await applicationService.updateStatus(app.id, nextStatus);
      setData((prev) => {
        if (!prev) return prev;
        return {
          ...prev,
          content: prev.content.map((item) => (item.id === app.id ? updated : item)),
        };
      });
      setSuccessMessage(formatApplicationStatusUpdatedMessage(app.companyName, nextStatus));
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to update application status.'));
    } finally {
      setUpdatingStatusId(null);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    try {
      await applicationService.remove(deleteTarget.id);
      const removedCompany = deleteTarget.companyName;
      setDeleteTarget(null);
      setSuccessMessage(`Deleted application for ${removedCompany}.`);

      if (data && data.content.length === 1 && urlFilters.page > 0) {
        updateUrlFilters({ page: urlFilters.page - 1 }, true);
      } else {
        await fetchApplications();
      }
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to delete application.'));
    } finally {
      setDeleting(false);
    }
  };

  const hasFilters = Boolean(urlFilters.search || urlFilters.status);
  const applications = data?.content ?? [];
  const totalElements = data?.totalElements ?? 0;
  const startItem = totalElements === 0 ? 0 : urlFilters.page * PAGE_SIZE + 1;
  const endItem =
    totalElements === 0 ? 0 : Math.min((urlFilters.page + 1) * PAGE_SIZE, totalElements);

  return (
    <div>
      <PageHeader
        title="Applications"
        description="Track, search, and update all of your job applications."
        actions={
          <Link
            to="/applications/new"
            className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
          >
            <Plus className="h-4 w-4" />
            <span>Add application</span>
          </Link>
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

      <div className="mb-5 flex flex-col gap-3 rounded-lg border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900 sm:flex-row sm:items-center">
        <div className="relative flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            placeholder="Search by company or job title..."
            aria-label="Search applications"
            className="block w-full rounded-md border border-slate-300 bg-white py-2 pl-9 pr-8 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
          {searchInput && (
            <button
              type="button"
              onClick={() => setSearchInput('')}
              aria-label="Clear search"
              className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200"
            >
              <X className="h-4 w-4" />
            </button>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <select
            value={urlFilters.status}
            onChange={(e) => handleStatusFilterChange(e.target.value as ApplicationStatus | '')}
            aria-label="Filter by status"
            className="rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          >
            <option value="">All statuses</option>
            {APPLICATION_STATUS_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>

          <button
            type="button"
            onClick={handleSortDirToggle}
            className="inline-flex items-center gap-1.5 rounded-md border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200 dark:hover:bg-slate-800"
          >
            <ArrowUpDown className="h-4 w-4 text-slate-500" />
            <span>Date: {urlFilters.sortDir === 'desc' ? 'Newest first' : 'Oldest first'}</span>
          </button>
        </div>
      </div>

      {loading ? (
        <LoadingSpinner label="Loading applications..." />
      ) : applications.length === 0 ? (
        hasFilters ? (
          <EmptyState
            icon={<Search className="h-5 w-5" />}
            title="No matching applications"
            description="No job applications match your current search or status filter."
            action={
              <button
                type="button"
                onClick={handleClearFilters}
                className="rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
              >
                Clear filters
              </button>
            }
          />
        ) : (
          <EmptyState
            icon={<Briefcase className="h-5 w-5" />}
            title="No applications yet"
            description="Add your first job application to start tracking your progress, interviews, and follow-ups."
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
        )
      ) : (
        <div className="overflow-hidden rounded-lg border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900">
          {/* Desktop table */}
          <div className="hidden overflow-x-auto md:block">
            <table className="min-w-full divide-y divide-slate-200 dark:divide-slate-800">
              <thead className="bg-slate-50 dark:bg-slate-900/60">
                <tr>
                  <th className="px-4 py-3 text-left text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
                    Role &amp; Company
                  </th>
                  <th className="px-4 py-3 text-left text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
                    Location
                  </th>
                  <th className="px-4 py-3 text-left text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
                    Applied
                  </th>
                  <th className="px-4 py-3 text-left text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
                    Status
                  </th>
                  <th className="px-4 py-3 text-right text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
                    Actions
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200 dark:divide-slate-800">
                {applications.map((app) => (
                  <tr
                    key={app.id}
                    className="hover:bg-slate-50/70 dark:hover:bg-slate-800/40"
                  >
                    <td className="px-4 py-3.5">
                      <Link
                        to={`/applications/${app.id}`}
                        className="block font-medium text-slate-900 hover:text-indigo-600 dark:text-slate-100 dark:hover:text-indigo-400"
                      >
                        {app.jobTitle}
                      </Link>
                      <p className="text-sm text-slate-600 dark:text-slate-400">
                        {app.companyName}
                      </p>
                    </td>
                    <td className="px-4 py-3.5 text-sm text-slate-600 dark:text-slate-400">
                      <span>{app.location || '—'}</span>
                      {app.workMode && (
                        <span className="block text-xs text-slate-500 dark:text-slate-500">
                          {WORK_MODE_LABELS[app.workMode]}
                        </span>
                      )}
                    </td>
                    <td className="whitespace-nowrap px-4 py-3.5 text-sm text-slate-600 dark:text-slate-400">
                      {formatLocalDate(app.applicationDate)}
                    </td>
                    <td className="px-4 py-3.5">
                      <div className="flex items-center gap-2">
                        <StatusBadge status={app.status} />
                        <select
                          aria-label={`Change status for ${app.companyName} ${app.jobTitle}`}
                          value={app.status}
                          disabled={updatingStatusId === app.id}
                          onChange={(e) =>
                            void handleInlineStatusChange(
                              app,
                              e.target.value as ApplicationStatus
                            )
                          }
                          className="rounded border border-slate-200 bg-white px-2 py-1 text-xs text-slate-700 focus:border-indigo-500 focus:outline-none disabled:opacity-50 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-300"
                        >
                          {APPLICATION_STATUS_OPTIONS.map((opt) => (
                            <option key={opt.value} value={opt.value}>
                              {opt.label}
                            </option>
                          ))}
                        </select>
                      </div>
                    </td>
                    <td className="whitespace-nowrap px-4 py-3.5 text-right text-sm">
                      <div className="inline-flex items-center gap-1">
                        <Link
                          to={`/applications/${app.id}`}
                          title="View details"
                          className="rounded p-1.5 text-slate-500 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100"
                        >
                          <Eye className="h-4 w-4" />
                        </Link>
                        <Link
                          to={`/applications/${app.id}/edit`}
                          title="Edit application"
                          className="rounded p-1.5 text-slate-500 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800 dark:hover:text-slate-100"
                        >
                          <Pencil className="h-4 w-4" />
                        </Link>
                        <button
                          type="button"
                          title="Delete application"
                          onClick={() => setDeleteTarget(app)}
                          className="rounded p-1.5 text-slate-500 hover:bg-red-50 hover:text-red-600 dark:text-slate-400 dark:hover:bg-red-950/50 dark:hover:text-red-400"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {/* Mobile cards */}
          <div className="divide-y divide-slate-200 dark:divide-slate-800 md:hidden">
            {applications.map((app) => (
              <div key={app.id} className="space-y-3 p-4">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <Link
                      to={`/applications/${app.id}`}
                      className="font-medium text-slate-900 hover:text-indigo-600 dark:text-slate-100 dark:hover:text-indigo-400"
                    >
                      {app.jobTitle}
                    </Link>
                    <p className="text-sm text-slate-600 dark:text-slate-400">
                      {app.companyName}
                    </p>
                  </div>
                  <StatusBadge status={app.status} />
                </div>

                <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-slate-500 dark:text-slate-400">
                  <span>Applied {formatLocalDate(app.applicationDate)}</span>
                  {app.location && <span>{app.location}</span>}
                  {app.workMode && <span>{WORK_MODE_LABELS[app.workMode]}</span>}
                </div>

                <div className="flex items-center justify-between gap-2 pt-1">
                  <select
                    aria-label={`Change status for ${app.companyName} ${app.jobTitle}`}
                    value={app.status}
                    disabled={updatingStatusId === app.id}
                    onChange={(e) =>
                      void handleInlineStatusChange(app, e.target.value as ApplicationStatus)
                    }
                    className="rounded border border-slate-300 bg-white px-2.5 py-1.5 text-xs text-slate-700 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-300"
                  >
                    {APPLICATION_STATUS_OPTIONS.map((opt) => (
                      <option key={opt.value} value={opt.value}>
                        {opt.label}
                      </option>
                    ))}
                  </select>

                  <div className="flex items-center gap-2">
                    <Link
                      to={`/applications/${app.id}`}
                      className="rounded border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
                    >
                      View
                    </Link>
                    <Link
                      to={`/applications/${app.id}/edit`}
                      className="rounded border border-slate-200 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
                    >
                      Edit
                    </Link>
                    <button
                      type="button"
                      onClick={() => setDeleteTarget(app)}
                      className="rounded border border-red-200 px-2.5 py-1 text-xs font-medium text-red-600 hover:bg-red-50 dark:border-red-900/60 dark:text-red-400 dark:hover:bg-red-950/40"
                    >
                      Delete
                    </button>
                  </div>
                </div>
              </div>
            ))}
          </div>

          {/* Pagination */}
          {data && data.totalPages > 0 && (
            <div className="flex flex-col items-center justify-between gap-3 border-t border-slate-200 px-4 py-3 text-sm text-slate-600 dark:border-slate-800 dark:text-slate-400 sm:flex-row">
              <p>
                Showing <span className="font-medium text-slate-900 dark:text-slate-100">{startItem}</span>–
                <span className="font-medium text-slate-900 dark:text-slate-100">{endItem}</span> of{' '}
                <span className="font-medium text-slate-900 dark:text-slate-100">{totalElements}</span>{' '}
                applications
              </p>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={data.first}
                  onClick={() =>
                    updateUrlFilters({ page: Math.max(0, urlFilters.page - 1) }, false)
                  }
                  className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200 dark:hover:bg-slate-800"
                >
                  Previous
                </button>
                <span className="text-xs">
                  Page {data.page + 1} of {data.totalPages}
                </span>
                <button
                  type="button"
                  disabled={data.last}
                  onClick={() => updateUrlFilters({ page: urlFilters.page + 1 }, false)}
                  className="rounded-md border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-200 dark:hover:bg-slate-800"
                >
                  Next
                </button>
              </div>
            </div>
          )}
        </div>
      )}

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete application"
        message={
          deleteTarget
            ? `Are you sure you want to delete your application for ${deleteTarget.jobTitle} at ${deleteTarget.companyName}? This action cannot be undone.`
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
