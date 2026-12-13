import { fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ErrorBoundary } from '../src/components/ErrorBoundary';
import { ThemeProvider } from '../src/context/ThemeContext';
import { AnalyticsPage } from '../src/pages/AnalyticsPage';
import { DashboardPage } from '../src/pages/DashboardPage';
import { analyticsService } from '../src/services/analyticsService';
import { dashboardService } from '../src/services/dashboardService';
import type { AnalyticsData } from '../src/types/analytics';
import type { DashboardData } from '../src/types/dashboard';

const POPULATED_DASHBOARD: DashboardData = {
  summary: {
    totalApplications: 8,
    appliedCount: 4,
    interviewsCount: 2,
    offersCount: 1,
    rejectionsCount: 1,
  },
  statusDistribution: [
    { status: 'SAVED', count: 0 },
    { status: 'APPLIED', count: 4 },
    { status: 'ASSESSMENT', count: 0 },
    { status: 'INTERVIEW', count: 2 },
    { status: 'OFFER', count: 1 },
    { status: 'REJECTED', count: 1 },
    { status: 'WITHDRAWN', count: 0 },
  ],
  monthlyActivity: [
    { month: '2026-02', label: 'Feb 2026', applicationsCount: 3, interviewsCount: 1 },
    { month: '2026-03', label: 'Mar 2026', applicationsCount: 5, interviewsCount: 1 },
  ],
  interviewTrends: [
    { month: '2026-03', label: 'Mar 2026', total: 2, passed: 1, failed: 0, pending: 1 },
  ],
  recentApplications: [
    {
      id: 1,
      companyName: 'Cloudflare',
      jobTitle: 'Systems Engineer',
      jobDescription: null,
      location: 'Remote',
      jobType: 'FULL_TIME',
      workMode: 'REMOTE',
      salaryRange: null,
      jobUrl: 'https://cloudflare.com',
      applicationDate: '2026-03-04',
      status: 'INTERVIEW',
      source: 'LinkedIn',
      notes: null,
      createdAt: '2026-03-04T10:00:00Z',
      updatedAt: '2026-03-04T10:00:00Z',
    },
  ],
  upcomingInterviews: [
    {
      id: 5,
      applicationId: 1,
      companyName: 'Cloudflare',
      jobTitle: 'Systems Engineer',
      interviewDate: '2099-04-12T15:00:00',
      interviewType: 'TECHNICAL',
      interviewRound: 2,
      interviewerName: 'Sam Lee',
      meetingLink: 'https://meet.example.com/cf',
      notes: null,
      outcome: 'PENDING',
      createdAt: '2026-03-05T10:00:00Z',
      updatedAt: '2026-03-05T10:00:00Z',
    },
  ],
  recentActivity: [
    {
      id: 99,
      actionType: 'APPLICATION_CREATED',
      entityType: 'APPLICATION',
      entityId: 1,
      description: 'Created application for Cloudflare - Systems Engineer',
      createdAt: '2026-03-04T10:00:00Z',
    },
  ],
};

const POPULATED_ANALYTICS: AnalyticsData = {
  startDate: null,
  endDate: null,
  totalApplications: 10,
  interviewedApplications: 4,
  offerApplications: 2,
  rejectedApplications: 3,
  interviewConversionRate: 40.0,
  offerConversionRate: 20.0,
  rejectionRate: 30.0,
  statusDistribution: [
    { status: 'APPLIED', count: 1 },
    { status: 'INTERVIEW', count: 4 },
    { status: 'OFFER', count: 2 },
    { status: 'REJECTED', count: 3 },
  ],
  monthlyTrends: [{ month: '2026-03', label: 'Mar 2026', count: 10 }],
  companyDistribution: [{ name: 'Cloudflare', count: 3, percentage: 30 }],
  sourceAnalysis: [{ name: 'LinkedIn', count: 6, percentage: 60 }],
};

describe('dashboard, analytics, error, loading, and error boundary states', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it('renders loading, KPI cards, recent applications, interviews, and activity on DashboardPage', async () => {
    vi.spyOn(dashboardService, 'getDashboard').mockResolvedValueOnce(POPULATED_DASHBOARD);

    render(
      <ThemeProvider>
        <MemoryRouter>
          <DashboardPage />
        </MemoryRouter>
      </ThemeProvider>
    );

    expect(screen.getByText('Loading dashboard...')).toBeInTheDocument();
    expect(await screen.findByText('Total Applications')).toBeInTheDocument();
    expect(screen.getByText('8')).toBeInTheDocument();
    expect(screen.getByText('Created application for Cloudflare - Systems Engineer')).toBeInTheDocument();
    expect(screen.getAllByText(/Cloudflare/).length).toBeGreaterThanOrEqual(2);
  });

  it('displays error alert when DashboardPage fails to load', async () => {
    vi.spyOn(dashboardService, 'getDashboard').mockRejectedValueOnce({
      isAxiosError: true,
      response: {
        status: 503,
        data: {
          status: 503,
          error: 'Service Unavailable',
          message: 'Service offline',
        },
      },
    });

    render(
      <ThemeProvider>
        <MemoryRouter>
          <DashboardPage />
        </MemoryRouter>
      </ThemeProvider>
    );

    expect(await screen.findByText('Service offline')).toBeInTheDocument();
  });

  it('renders AnalyticsPage metrics, empty state, and client date-range validation', async () => {
    const emptyAnalytics: AnalyticsData = {
      ...POPULATED_ANALYTICS,
      totalApplications: 0,
      interviewedApplications: 0,
      offerApplications: 0,
      rejectedApplications: 0,
      interviewConversionRate: 0,
      offerConversionRate: 0,
      rejectionRate: 0,
      statusDistribution: [],
      monthlyTrends: [],
      companyDistribution: [],
      sourceAnalysis: [],
    };

    const getAnalyticsSpy = vi
      .spyOn(analyticsService, 'getAnalytics')
      .mockResolvedValueOnce(POPULATED_ANALYTICS)
      .mockResolvedValueOnce(emptyAnalytics);

    render(
      <ThemeProvider>
        <MemoryRouter>
          <AnalyticsPage />
        </MemoryRouter>
      </ThemeProvider>
    );

    expect(screen.getByText('Calculating analytics...')).toBeInTheDocument();
    expect(await screen.findByText('40.0%')).toBeInTheDocument();
    expect(screen.getByText('20.0%')).toBeInTheDocument();
    expect(screen.getByText('30.0%')).toBeInTheDocument();

    // Invalid date range blocks submit and renders validation alert without extra request
    fireEvent.change(screen.getByLabelText('Start date'), { target: { value: '2026-04-01' } });
    fireEvent.change(screen.getByLabelText('End date'), { target: { value: '2026-03-01' } });
    fireEvent.click(screen.getByRole('button', { name: 'Apply' }));

    expect(await screen.findByText('Start date must not be after end date.')).toBeInTheDocument();
    expect(getAnalyticsSpy).toHaveBeenCalledTimes(1);

    // Valid date range returning 0 matches shows empty analytics state
    fireEvent.change(screen.getByLabelText('Start date'), { target: { value: '2026-01-01' } });
    fireEvent.change(screen.getByLabelText('End date'), { target: { value: '2026-01-31' } });
    fireEvent.click(screen.getByRole('button', { name: 'Apply' }));

    expect(await screen.findByText('No applications in this date range')).toBeInTheDocument();
  });

  it('catches rendering errors in ErrorBoundary and recovers on Try again', () => {
    const consoleSpy = vi.spyOn(console, 'error').mockImplementation(() => {});
    let shouldThrow = true;

    function Bomb() {
      if (shouldThrow) {
        throw new Error('Boom during render');
      }
      return <div>Recovered safely</div>;
    }

    render(
      <ErrorBoundary onReset={() => { shouldThrow = false; }}>
        <Bomb />
      </ErrorBoundary>
    );

    expect(screen.getByRole('heading', { name: 'Something went wrong' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(screen.getByText('Recovered safely')).toBeInTheDocument();
    consoleSpy.mockRestore();
  });
});
