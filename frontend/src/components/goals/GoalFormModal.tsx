import { useEffect, useState, type FormEvent } from 'react';
import { X } from 'lucide-react';
import type { Goal, GoalPeriodType, GoalRequest } from '../../types/goal';
import { Alert } from '../ui/Alert';

interface GoalFormModalProps {
  open: boolean;
  goal?: Goal | null;
  presetPeriod?: GoalPeriodType;
  submitting: boolean;
  error: string | null;
  fieldErrors: Record<string, string>;
  onDismissError?: () => void;
  onClose: () => void;
  onSubmit: (payload: GoalRequest) => Promise<void> | void;
}

const INPUT_CLASS =
  'mt-1 block w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100';

function toIsoDate(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function getDefaultRange(periodType: GoalPeriodType): { startDate: string; endDate: string } {
  const now = new Date();
  if (periodType === 'WEEKLY') {
    const day = now.getDay(); // 0=Sun..6=Sat
    const diffToMonday = day === 0 ? -6 : 1 - day;
    const monday = new Date(now.getFullYear(), now.getMonth(), now.getDate() + diffToMonday);
    const sunday = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + 6);
    return { startDate: toIsoDate(monday), endDate: toIsoDate(sunday) };
  }
  const firstDay = new Date(now.getFullYear(), now.getMonth(), 1);
  const lastDay = new Date(now.getFullYear(), now.getMonth() + 1, 0);
  return { startDate: toIsoDate(firstDay), endDate: toIsoDate(lastDay) };
}

function computeEndDate(periodType: GoalPeriodType, startDateStr: string): string {
  const parts = startDateStr.split('-').map(Number);
  if (parts.length !== 3 || parts.some(Number.isNaN)) return '';
  const start = new Date(parts[0], parts[1] - 1, parts[2]);
  if (periodType === 'WEEKLY') {
    const end = new Date(start.getFullYear(), start.getMonth(), start.getDate() + 6);
    return toIsoDate(end);
  }
  if (start.getDate() === 1) {
    const end = new Date(start.getFullYear(), start.getMonth() + 1, 0);
    return toIsoDate(end);
  }
  const end = new Date(start.getFullYear(), start.getMonth() + 1, start.getDate() - 1);
  return toIsoDate(end);
}

export function GoalFormModal({
  open,
  goal,
  presetPeriod = 'WEEKLY',
  submitting,
  error,
  fieldErrors,
  onDismissError,
  onClose,
  onSubmit,
}: GoalFormModalProps) {
  const isEditing = Boolean(goal);

  const [periodType, setPeriodType] = useState<GoalPeriodType>('WEEKLY');
  const [targetCount, setTargetCount] = useState('5');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [title, setTitle] = useState('');
  const [clientErrors, setClientErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!open) return;

    if (goal) {
      setPeriodType(goal.periodType);
      setTargetCount(String(goal.targetCount));
      setStartDate(goal.startDate);
      setEndDate(goal.endDate);
      setTitle(goal.title ?? '');
    } else {
      const range = getDefaultRange(presetPeriod);
      setPeriodType(presetPeriod);
      setTargetCount(presetPeriod === 'WEEKLY' ? '5' : '20');
      setStartDate(range.startDate);
      setEndDate(range.endDate);
      setTitle('');
    }
    setClientErrors({});
  }, [open, goal, presetPeriod]);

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

  const handlePeriodChange = (nextPeriod: GoalPeriodType) => {
    setPeriodType(nextPeriod);
    if (!isEditing) {
      const range = getDefaultRange(nextPeriod);
      setStartDate(range.startDate);
      setEndDate(range.endDate);
      setTargetCount(nextPeriod === 'WEEKLY' ? '5' : '20');
    } else if (startDate) {
      setEndDate(computeEndDate(nextPeriod, startDate));
    }
  };

  const handleStartDateChange = (nextStart: string) => {
    setStartDate(nextStart);
    const computed = computeEndDate(periodType, nextStart);
    if (computed) {
      setEndDate(computed);
    }
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const nextErrors: Record<string, string> = {};

    const parsedTarget = Number(targetCount);
    if (!targetCount || Number.isNaN(parsedTarget) || parsedTarget < 1 || parsedTarget > 1000) {
      nextErrors.targetCount = 'Target must be between 1 and 1000';
    }
    if (!startDate) {
      nextErrors.startDate = 'Start date is required';
    }
    if (endDate && startDate && endDate < startDate) {
      nextErrors.endDate = 'End date must not be before start date';
    }

    if (Object.keys(nextErrors).length > 0) {
      setClientErrors(nextErrors);
      return;
    }

    setClientErrors({});
    void onSubmit({
      periodType,
      targetCount: parsedTarget,
      startDate,
      endDate: endDate || null,
      title: title.trim() || null,
    });
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="goal-modal-title"
    >
      <div className="w-full max-w-lg rounded-lg border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900">
        <div className="mb-5 flex items-center justify-between border-b border-slate-200 pb-3 dark:border-slate-800">
          <h2
            id="goal-modal-title"
            className="text-lg font-semibold text-slate-900 dark:text-slate-100"
          >
            {isEditing ? 'Edit target' : 'Set application target'}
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
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label
                htmlFor="goal-periodType"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                Period <span className="text-red-600">*</span>
              </label>
              <select
                id="goal-periodType"
                value={periodType}
                onChange={(e) => handlePeriodChange(e.target.value as GoalPeriodType)}
                className={INPUT_CLASS}
              >
                <option value="WEEKLY">Weekly</option>
                <option value="MONTHLY">Monthly</option>
              </select>
            </div>

            <div>
              <label
                htmlFor="goal-targetCount"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                Target applications <span className="text-red-600">*</span>
              </label>
              <input
                id="goal-targetCount"
                type="number"
                min={1}
                max={1000}
                required
                value={targetCount}
                onChange={(e) => setTargetCount(e.target.value)}
                className={INPUT_CLASS}
              />
              {mergedErrors.targetCount && (
                <p className="mt-1 text-xs text-red-600 dark:text-red-400">
                  {mergedErrors.targetCount}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="goal-startDate"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                Start date <span className="text-red-600">*</span>
              </label>
              <input
                id="goal-startDate"
                type="date"
                required
                value={startDate}
                onChange={(e) => handleStartDateChange(e.target.value)}
                className={INPUT_CLASS}
              />
              {mergedErrors.startDate && (
                <p className="mt-1 text-xs text-red-600 dark:text-red-400">
                  {mergedErrors.startDate}
                </p>
              )}
            </div>

            <div>
              <label
                htmlFor="goal-endDate"
                className="block text-sm font-medium text-slate-700 dark:text-slate-300"
              >
                End date
              </label>
              <input
                id="goal-endDate"
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                className={INPUT_CLASS}
              />
              {mergedErrors.endDate && (
                <p className="mt-1 text-xs text-red-600 dark:text-red-400">
                  {mergedErrors.endDate}
                </p>
              )}
            </div>
          </div>

          <div>
            <label
              htmlFor="goal-title"
              className="block text-sm font-medium text-slate-700 dark:text-slate-300"
            >
              Title (optional)
            </label>
            <input
              id="goal-title"
              type="text"
              maxLength={150}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g. Focus on backend internships"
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
              {submitting ? 'Saving...' : isEditing ? 'Save changes' : 'Save target'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
