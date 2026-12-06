import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import type {
  ApplicationRequest,
  ApplicationStatus,
  JobType,
  WorkMode,
} from '../../types/application';
import {
  APPLICATION_STATUS_OPTIONS,
  JOB_TYPE_OPTIONS,
  WORK_MODE_OPTIONS,
  getSafeHttpUrl,
  getTodayIsoDate,
} from '../../utils/applicationLabels';
import { Alert } from '../ui/Alert';

interface ApplicationFormProps {
  initialValues?: Partial<ApplicationRequest>;
  submitLabel: string;
  submitting: boolean;
  error: string | null;
  fieldErrors: Record<string, string>;
  onDismissError?: () => void;
  onSubmit: (payload: ApplicationRequest) => Promise<void> | void;
  cancelTo: string;
}

const INPUT_CLASS =
  'mt-1 block w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100';

export function ApplicationForm({
  initialValues,
  submitLabel,
  submitting,
  error,
  fieldErrors,
  onDismissError,
  onSubmit,
  cancelTo,
}: ApplicationFormProps) {
  const [companyName, setCompanyName] = useState(initialValues?.companyName ?? '');
  const [jobTitle, setJobTitle] = useState(initialValues?.jobTitle ?? '');
  const [status, setStatus] = useState<ApplicationStatus>(initialValues?.status ?? 'APPLIED');
  const [applicationDate, setApplicationDate] = useState(
    initialValues?.applicationDate ?? getTodayIsoDate()
  );
  const [location, setLocation] = useState(initialValues?.location ?? '');
  const [jobType, setJobType] = useState<JobType | ''>(initialValues?.jobType ?? '');
  const [workMode, setWorkMode] = useState<WorkMode | ''>(initialValues?.workMode ?? '');
  const [salaryRange, setSalaryRange] = useState(initialValues?.salaryRange ?? '');
  const [source, setSource] = useState(initialValues?.source ?? '');
  const [jobUrl, setJobUrl] = useState(initialValues?.jobUrl ?? '');
  const [jobDescription, setJobDescription] = useState(initialValues?.jobDescription ?? '');
  const [notes, setNotes] = useState(initialValues?.notes ?? '');
  const [clientErrors, setClientErrors] = useState<Record<string, string>>({});

  const mergedErrors = { ...fieldErrors, ...clientErrors };

  const normalizeOptional = (val: string): string | null => {
    const trimmed = val.trim();
    return trimmed.length > 0 ? trimmed : null;
  };

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    const nextErrors: Record<string, string> = {};

    if (!companyName.trim()) {
      nextErrors.companyName = 'Company name is required';
    }
    if (!jobTitle.trim()) {
      nextErrors.jobTitle = 'Job title is required';
    }
    if (!applicationDate) {
      nextErrors.applicationDate = 'Application date is required';
    }
    if (jobUrl.trim() && !getSafeHttpUrl(jobUrl)) {
      nextErrors.jobUrl = 'Please enter a valid http:// or https:// URL';
    }

    if (Object.keys(nextErrors).length > 0) {
      setClientErrors(nextErrors);
      return;
    }

    setClientErrors({});
    void onSubmit({
      companyName: companyName.trim(),
      jobTitle: jobTitle.trim(),
      jobDescription: normalizeOptional(jobDescription),
      location: normalizeOptional(location),
      jobType: jobType || null,
      workMode: workMode || null,
      salaryRange: normalizeOptional(salaryRange),
      jobUrl: normalizeOptional(jobUrl),
      applicationDate,
      status,
      source: normalizeOptional(source),
      notes: normalizeOptional(notes),
    });
  };

  return (
    <form
      onSubmit={handleSubmit}
      className="rounded-lg border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900"
    >
      {error && (
        <div className="mb-5">
          <Alert variant="error" message={error} onDismiss={onDismissError} />
        </div>
      )}

      <div className="grid gap-5 sm:grid-cols-2">
        <div>
          <label
            htmlFor="companyName"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Company name <span className="text-red-600">*</span>
          </label>
          <input
            id="companyName"
            type="text"
            maxLength={150}
            required
            value={companyName}
            onChange={(e) => setCompanyName(e.target.value)}
            placeholder="e.g. Stripe"
            className={INPUT_CLASS}
          />
          {mergedErrors.companyName && (
            <p className="mt-1 text-xs text-red-600 dark:text-red-400">
              {mergedErrors.companyName}
            </p>
          )}
        </div>

        <div>
          <label
            htmlFor="jobTitle"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Job title <span className="text-red-600">*</span>
          </label>
          <input
            id="jobTitle"
            type="text"
            maxLength={150}
            required
            value={jobTitle}
            onChange={(e) => setJobTitle(e.target.value)}
            placeholder="e.g. Software Engineer Intern"
            className={INPUT_CLASS}
          />
          {mergedErrors.jobTitle && (
            <p className="mt-1 text-xs text-red-600 dark:text-red-400">{mergedErrors.jobTitle}</p>
          )}
        </div>

        <div>
          <label
            htmlFor="status"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Status <span className="text-red-600">*</span>
          </label>
          <select
            id="status"
            value={status}
            onChange={(e) => setStatus(e.target.value as ApplicationStatus)}
            className={INPUT_CLASS}
          >
            {APPLICATION_STATUS_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
          {mergedErrors.status && (
            <p className="mt-1 text-xs text-red-600 dark:text-red-400">{mergedErrors.status}</p>
          )}
        </div>

        <div>
          <label
            htmlFor="applicationDate"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Application date <span className="text-red-600">*</span>
          </label>
          <input
            id="applicationDate"
            type="date"
            required
            value={applicationDate}
            onChange={(e) => setApplicationDate(e.target.value)}
            className={INPUT_CLASS}
          />
          {mergedErrors.applicationDate && (
            <p className="mt-1 text-xs text-red-600 dark:text-red-400">
              {mergedErrors.applicationDate}
            </p>
          )}
        </div>

        <div>
          <label
            htmlFor="location"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Location
          </label>
          <input
            id="location"
            type="text"
            maxLength={150}
            value={location}
            onChange={(e) => setLocation(e.target.value)}
            placeholder="e.g. Bengaluru, India"
            className={INPUT_CLASS}
          />
          {mergedErrors.location && (
            <p className="mt-1 text-xs text-red-600 dark:text-red-400">{mergedErrors.location}</p>
          )}
        </div>

        <div>
          <label
            htmlFor="workMode"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Work mode
          </label>
          <select
            id="workMode"
            value={workMode}
            onChange={(e) => setWorkMode(e.target.value as WorkMode | '')}
            className={INPUT_CLASS}
          >
            <option value="">Select work mode</option>
            {WORK_MODE_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label
            htmlFor="jobType"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Job type
          </label>
          <select
            id="jobType"
            value={jobType}
            onChange={(e) => setJobType(e.target.value as JobType | '')}
            className={INPUT_CLASS}
          >
            <option value="">Select job type</option>
            {JOB_TYPE_OPTIONS.map((opt) => (
              <option key={opt.value} value={opt.value}>
                {opt.label}
              </option>
            ))}
          </select>
        </div>

        <div>
          <label
            htmlFor="salaryRange"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Salary range
          </label>
          <input
            id="salaryRange"
            type="text"
            maxLength={100}
            value={salaryRange}
            onChange={(e) => setSalaryRange(e.target.value)}
            placeholder="e.g. $80k - $100k"
            className={INPUT_CLASS}
          />
          {mergedErrors.salaryRange && (
            <p className="mt-1 text-xs text-red-600 dark:text-red-400">
              {mergedErrors.salaryRange}
            </p>
          )}
        </div>

        <div>
          <label
            htmlFor="source"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Source
          </label>
          <input
            id="source"
            type="text"
            maxLength={100}
            value={source}
            onChange={(e) => setSource(e.target.value)}
            placeholder="e.g. LinkedIn, Company Website, Referral"
            className={INPUT_CLASS}
          />
          {mergedErrors.source && (
            <p className="mt-1 text-xs text-red-600 dark:text-red-400">{mergedErrors.source}</p>
          )}
        </div>

        <div>
          <label
            htmlFor="jobUrl"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Job posting URL
          </label>
          <input
            id="jobUrl"
            type="url"
            maxLength={500}
            value={jobUrl}
            onChange={(e) => setJobUrl(e.target.value)}
            placeholder="https://company.com/careers/role"
            className={INPUT_CLASS}
          />
          {mergedErrors.jobUrl && (
            <p className="mt-1 text-xs text-red-600 dark:text-red-400">{mergedErrors.jobUrl}</p>
          )}
        </div>

        <div className="sm:col-span-2">
          <label
            htmlFor="jobDescription"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Job description
          </label>
          <textarea
            id="jobDescription"
            rows={4}
            value={jobDescription}
            onChange={(e) => setJobDescription(e.target.value)}
            placeholder="Key responsibilities, tech stack, or requirements..."
            className={INPUT_CLASS}
          />
        </div>

        <div className="sm:col-span-2">
          <label
            htmlFor="notes"
            className="block text-sm font-medium text-slate-700 dark:text-slate-300"
          >
            Notes
          </label>
          <textarea
            id="notes"
            rows={3}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Referral details, recruiter contact, or preparation reminders..."
            className={INPUT_CLASS}
          />
        </div>
      </div>

      <div className="mt-6 flex items-center justify-end gap-3 border-t border-slate-200 pt-5 dark:border-slate-800">
        <Link
          to={cancelTo}
          className="rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
        >
          Cancel
        </Link>
        <button
          type="submit"
          disabled={submitting}
          className="rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {submitting ? 'Saving...' : submitLabel}
        </button>
      </div>
    </form>
  );
}
