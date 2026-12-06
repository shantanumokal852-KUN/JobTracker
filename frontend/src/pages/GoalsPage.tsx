import { useCallback, useEffect, useMemo, useState } from 'react';
import { CheckCircle2, Pencil, Plus, Target, Trash2 } from 'lucide-react';
import { GoalFormModal, getDefaultRange } from '../components/goals/GoalFormModal';
import { Alert } from '../components/ui/Alert';
import { ConfirmDialog } from '../components/ui/ConfirmDialog';
import { EmptyState } from '../components/ui/EmptyState';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { PageHeader } from '../components/ui/PageHeader';
import { extractErrorMessage, extractFieldErrors } from '../services/api';
import { goalService } from '../services/goalService';
import type { Goal, GoalPeriodType, GoalRequest } from '../types/goal';
import { formatLocalDate } from '../utils/applicationLabels';

export function GoalsPage() {
  const [goals, setGoals] = useState<Goal[]>([]);
  const [periodFilter, setPeriodFilter] = useState<'ALL' | GoalPeriodType>('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);

  const [modalOpen, setModalOpen] = useState(false);
  const [editingGoal, setEditingGoal] = useState<Goal | null>(null);
  const [presetPeriod, setPresetPeriod] = useState<GoalPeriodType>('WEEKLY');
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);
  const [modalFieldErrors, setModalFieldErrors] = useState<Record<string, string>>({});

  const [deleteTarget, setDeleteTarget] = useState<Goal | null>(null);
  const [deleting, setDeleting] = useState(false);

  const loadGoals = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await goalService.list();
      setGoals(data);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load goals.'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void loadGoals();
  }, [loadGoals]);

  const currentWeekRange = useMemo(() => getDefaultRange('WEEKLY'), []);
  const currentMonthRange = useMemo(() => getDefaultRange('MONTHLY'), []);

  const currentWeekGoal = useMemo(
    () =>
      goals.find(
        (g) =>
          g.periodType === 'WEEKLY' &&
          g.startDate <= currentWeekRange.endDate &&
          g.endDate >= currentWeekRange.startDate
      ) ?? null,
    [goals, currentWeekRange]
  );

  const currentMonthGoal = useMemo(
    () =>
      goals.find(
        (g) =>
          g.periodType === 'MONTHLY' &&
          g.startDate <= currentMonthRange.endDate &&
          g.endDate >= currentMonthRange.startDate
      ) ?? null,
    [goals, currentMonthRange]
  );

  const filteredGoals = useMemo(() => {
    if (periodFilter === 'ALL') return goals;
    return goals.filter((g) => g.periodType === periodFilter);
  }, [goals, periodFilter]);

  const openCreateModal = (period: GoalPeriodType = 'WEEKLY') => {
    setEditingGoal(null);
    setPresetPeriod(period);
    setModalError(null);
    setModalFieldErrors({});
    setModalOpen(true);
  };

  const openEditModal = (goal: Goal) => {
    setEditingGoal(goal);
    setPresetPeriod(goal.periodType);
    setModalError(null);
    setModalFieldErrors({});
    setModalOpen(true);
  };

  const handleSaveGoal = async (payload: GoalRequest) => {
    setSubmitting(true);
    setModalError(null);
    setModalFieldErrors({});
    try {
      if (editingGoal) {
        await goalService.update(editingGoal.id, payload);
        setSuccessMessage('Application target updated.');
      } else {
        await goalService.create(payload);
        setSuccessMessage('Application target created.');
      }
      setModalOpen(false);
      await loadGoals();
    } catch (err) {
      setModalError(extractErrorMessage(err, 'Failed to save goal.'));
      setModalFieldErrors(extractFieldErrors(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setDeleting(true);
    setError(null);
    try {
      await goalService.remove(deleteTarget.id);
      setDeleteTarget(null);
      setSuccessMessage('Goal deleted.');
      await loadGoals();
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to delete goal.'));
    } finally {
      setDeleting(false);
    }
  };

  const renderProgressBar = (goal: Goal) => (
    <div className="mt-3">
      <div className="mb-1.5 flex items-center justify-between text-xs">
        <span className="font-medium text-slate-700 dark:text-slate-300">
          {goal.completedCount} of {goal.targetCount} applications
        </span>
        <span className="font-semibold text-slate-900 dark:text-slate-100">
          {goal.progressPercentage.toFixed(0)}%
        </span>
      </div>
      <div className="h-2 w-full overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
        <div
          className={`h-full rounded-full transition-all ${
            goal.achieved ? 'bg-emerald-600' : 'bg-indigo-600'
          }`}
          style={{ width: `${Math.min(100, goal.progressPercentage)}%` }}
        />
      </div>
    </div>
  );

  return (
    <div className="space-y-6">
      <PageHeader
        title="Goals"
        description="Set weekly and monthly application targets and track your progress."
        actions={
          <button
            type="button"
            onClick={() => openCreateModal('WEEKLY')}
            className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
          >
            <Plus className="h-4 w-4" />
            <span>New target</span>
          </button>
        }
      />

      {successMessage && (
        <Alert
          variant="success"
          message={successMessage}
          onDismiss={() => setSuccessMessage(null)}
        />
      )}

      {error && <Alert variant="error" message={error} onDismiss={() => setError(null)} />}

      {loading ? (
        <LoadingSpinner label="Loading goals..." />
      ) : (
        <>
          {/* Current Week & Current Month Cards */}
          <section className="grid gap-4 md:grid-cols-2">
            {[
              {
                label: 'Current week target',
                period: 'WEEKLY' as GoalPeriodType,
                goal: currentWeekGoal,
                range: currentWeekRange,
              },
              {
                label: 'Current month target',
                period: 'MONTHLY' as GoalPeriodType,
                goal: currentMonthGoal,
                range: currentMonthRange,
              },
            ].map(({ label, period, goal, range }) => (
              <div
                key={period}
                className="rounded-lg border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900"
              >
                <div className="flex items-start justify-between gap-3">
                  <div>
                    <span className="text-xs font-semibold uppercase tracking-wide text-slate-500 dark:text-slate-400">
                      {label}
                    </span>
                    <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                      {goal
                        ? `${formatLocalDate(goal.startDate)} – ${formatLocalDate(goal.endDate)}`
                        : `${formatLocalDate(range.startDate)} – ${formatLocalDate(range.endDate)}`}
                    </p>
                  </div>

                  {goal ? (
                    <button
                      type="button"
                      onClick={() => openEditModal(goal)}
                      className="rounded-md border border-slate-300 px-2.5 py-1 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
                    >
                      Edit
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => openCreateModal(period)}
                      className="rounded-md bg-indigo-600 px-2.5 py-1 text-xs font-medium text-white hover:bg-indigo-700"
                    >
                      Set target
                    </button>
                  )}
                </div>

                {goal ? (
                  <>
                    <div className="mt-3 flex items-center gap-2">
                      <span className="text-lg font-semibold text-slate-900 dark:text-slate-100">
                        {goal.title || (period === 'WEEKLY' ? 'Weekly Goal' : 'Monthly Goal')}
                      </span>
                      {goal.achieved && (
                        <span className="inline-flex items-center gap-1 rounded bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-300">
                          <CheckCircle2 className="h-3.5 w-3.5" />
                          Target met
                        </span>
                      )}
                    </div>
                    {renderProgressBar(goal)}
                  </>
                ) : (
                  <p className="mt-4 text-sm text-slate-500 dark:text-slate-400">
                    No {period.toLowerCase()} target set for this period yet.
                  </p>
                )}
              </div>
            ))}
          </section>

          {/* All Goals */}
          <section className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                All targets ({filteredGoals.length})
              </h2>
              <div className="inline-flex rounded-md border border-slate-200 bg-slate-50 p-1 dark:border-slate-800 dark:bg-slate-950">
                {(['ALL', 'WEEKLY', 'MONTHLY'] as const).map((tab) => (
                  <button
                    key={tab}
                    type="button"
                    onClick={() => setPeriodFilter(tab)}
                    className={`rounded px-3 py-1 text-xs font-medium transition-colors ${
                      periodFilter === tab
                        ? 'bg-white text-slate-900 shadow-sm dark:bg-slate-800 dark:text-slate-100'
                        : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100'
                    }`}
                  >
                    {tab === 'ALL' ? 'All' : tab === 'WEEKLY' ? 'Weekly' : 'Monthly'}
                  </button>
                ))}
              </div>
            </div>

            {filteredGoals.length === 0 ? (
              <EmptyState
                icon={<Target className="h-5 w-5" />}
                title="No goals yet"
                description="Set a weekly or monthly application target to stay consistent in your job search."
                action={
                  <button
                    type="button"
                    onClick={() => openCreateModal('WEEKLY')}
                    className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
                  >
                    <Plus className="h-4 w-4" />
                    <span>Set target</span>
                  </button>
                }
              />
            ) : (
              <div className="space-y-3">
                {filteredGoals.map((goal) => (
                  <div
                    key={goal.id}
                    className="rounded-lg border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900"
                  >
                    <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                      <div>
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="inline-flex items-center rounded bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                            {goal.periodType === 'WEEKLY' ? 'Weekly' : 'Monthly'}
                          </span>
                          {goal.achieved && (
                            <span className="inline-flex items-center gap-1 rounded bg-emerald-50 px-2 py-0.5 text-xs font-medium text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-300">
                              <CheckCircle2 className="h-3.5 w-3.5" />
                              Target met
                            </span>
                          )}
                        </div>
                        <h3 className="mt-2 text-base font-semibold text-slate-900 dark:text-slate-100">
                          {goal.title ||
                            `${goal.periodType === 'WEEKLY' ? 'Weekly' : 'Monthly'} Application Target`}
                        </h3>
                        <p className="text-xs text-slate-500 dark:text-slate-400">
                          {formatLocalDate(goal.startDate)} – {formatLocalDate(goal.endDate)}
                        </p>
                      </div>

                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() => openEditModal(goal)}
                          title="Edit goal"
                          className="rounded-md border border-slate-200 p-1.5 text-slate-600 hover:bg-slate-50 hover:text-slate-900 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800 dark:hover:text-slate-100"
                        >
                          <Pencil className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setDeleteTarget(goal)}
                          title="Delete goal"
                          className="rounded-md border border-slate-200 p-1.5 text-slate-600 hover:border-red-200 hover:bg-red-50 hover:text-red-600 dark:border-slate-700 dark:text-slate-300 dark:hover:border-red-900/60 dark:hover:bg-red-950/40 dark:hover:text-red-400"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </div>

                    {renderProgressBar(goal)}
                  </div>
                ))}
              </div>
            )}
          </section>
        </>
      )}

      <GoalFormModal
        open={modalOpen}
        goal={editingGoal}
        presetPeriod={presetPeriod}
        submitting={submitting}
        error={modalError}
        fieldErrors={modalFieldErrors}
        onDismissError={() => setModalError(null)}
        onClose={() => {
          if (!submitting) setModalOpen(false);
        }}
        onSubmit={handleSaveGoal}
      />

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        title="Delete goal"
        message="Are you sure you want to delete this application target?"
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
