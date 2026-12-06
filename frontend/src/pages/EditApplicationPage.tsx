import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import { ApplicationForm } from '../components/applications/ApplicationForm';
import { Alert } from '../components/ui/Alert';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { PageHeader } from '../components/ui/PageHeader';
import { extractErrorMessage, extractFieldErrors } from '../services/api';
import { applicationService } from '../services/applicationService';
import type { ApplicationRequest, JobApplication } from '../types/application';

export function EditApplicationPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();

  const [application, setApplication] = useState<JobApplication | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!id) {
      setLoadError('Invalid application identifier.');
      setLoading(false);
      return;
    }

    let cancelled = false;
    setLoading(true);
    setLoadError(null);

    applicationService
      .getById(id)
      .then((res) => {
        if (!cancelled) {
          setApplication(res);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setLoadError(extractErrorMessage(err, 'Unable to load job application.'));
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [id]);

  const handleUpdate = async (payload: ApplicationRequest) => {
    if (!id) return;
    setSubmitting(true);
    setSubmitError(null);
    setFieldErrors({});
    try {
      await applicationService.update(id, payload);
      navigate(`/applications/${id}`, {
        replace: true,
        state: { successMessage: 'Application updated successfully.' },
      });
    } catch (err) {
      setSubmitError(extractErrorMessage(err, 'Failed to update job application.'));
      setFieldErrors(extractFieldErrors(err));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return <LoadingSpinner label="Loading application..." />;
  }

  if (loadError || !application) {
    return (
      <div className="space-y-4">
        <Link
          to="/applications"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to applications</span>
        </Link>
        <Alert variant="error" message={loadError || 'Job application not found.'} />
      </div>
    );
  }

  return (
    <div>
      <div className="mb-4">
        <Link
          to={`/applications/${application.id}`}
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-slate-100"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to details</span>
        </Link>
      </div>

      <PageHeader
        title="Edit application"
        description={`${application.jobTitle} at ${application.companyName}`}
      />

      <ApplicationForm
        initialValues={{
          companyName: application.companyName,
          jobTitle: application.jobTitle,
          jobDescription: application.jobDescription ?? '',
          location: application.location ?? '',
          jobType: application.jobType,
          workMode: application.workMode,
          salaryRange: application.salaryRange ?? '',
          jobUrl: application.jobUrl ?? '',
          applicationDate: application.applicationDate,
          status: application.status,
          source: application.source ?? '',
          notes: application.notes ?? '',
        }}
        submitLabel="Save changes"
        submitting={submitting}
        error={submitError}
        fieldErrors={fieldErrors}
        onDismissError={() => setSubmitError(null)}
        onSubmit={handleUpdate}
        cancelTo={`/applications/${application.id}`}
      />
    </div>
  );
}
