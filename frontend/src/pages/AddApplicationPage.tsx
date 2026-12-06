import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { ApplicationForm } from '../components/applications/ApplicationForm';
import { PageHeader } from '../components/ui/PageHeader';
import { extractErrorMessage, extractFieldErrors } from '../services/api';
import { applicationService } from '../services/applicationService';
import type { ApplicationRequest } from '../types/application';

export function AddApplicationPage() {
  const navigate = useNavigate();
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const handleCreate = async (payload: ApplicationRequest) => {
    setSubmitting(true);
    setError(null);
    setFieldErrors({});
    try {
      const created = await applicationService.create(payload);
      navigate(`/applications/${created.id}`, {
        replace: true,
        state: { successMessage: 'Application added successfully.' },
      });
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to save job application.'));
      setFieldErrors(extractFieldErrors(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div>
      <div className="mb-4">
        <Link
          to="/applications"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to applications</span>
        </Link>
      </div>

      <PageHeader
        title="Add application"
        description="Record a new job opportunity and track its progress."
      />

      <ApplicationForm
        submitLabel="Save application"
        submitting={submitting}
        error={error}
        fieldErrors={fieldErrors}
        onDismissError={() => setError(null)}
        onSubmit={handleCreate}
        cancelTo="/applications"
      />
    </div>
  );
}
