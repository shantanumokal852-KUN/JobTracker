import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { BarChart3, Plus } from 'lucide-react';
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { Alert } from '../components/ui/Alert';
import { EmptyState } from '../components/ui/EmptyState';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { PageHeader } from '../components/ui/PageHeader';
import { useTheme } from '../context/ThemeContext';
import { extractErrorMessage } from '../services/api';
import { analyticsService } from '../services/analyticsService';
import type { AnalyticsData } from '../types/analytics';
import { getTodayIsoDate } from '../utils/applicationLabels';

const SOURCE_COLORS = [
  '#4f46e5',
  '#2563eb',
  '#0d9488',
  '#d97706',
  '#64748b',
  '#059669',
  '#7c3aed',
];

function offsetDateIso(daysAgo: number): string {
  const date = new Date();
  date.setDate(date.getDate() - daysAgo);
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function AnalyticsPage() {
  const { theme } = useTheme();
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [appliedStartDate, setAppliedStartDate] = useState('');
  const [appliedEndDate, setAppliedEndDate] = useState('');

  const [data, setData] = useState<AnalyticsData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadAnalytics = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const result = await analyticsService.getAnalytics({
        startDate: appliedStartDate || undefined,
        endDate: appliedEndDate || undefined,
      });
      setData(result);
    } catch (err) {
      setError(extractErrorMessage(err, 'Failed to load analytics.'));
    } finally {
      setLoading(false);
    }
  }, [appliedStartDate, appliedEndDate]);

  useEffect(() => {
    void loadAnalytics();
  }, [loadAnalytics]);

  const handleApplyFilter = () => {
    if (startDate && endDate && startDate > endDate) {
      setError('Start date must not be after end date.');
      return;
    }
    setAppliedStartDate(startDate);
    setAppliedEndDate(endDate);
  };

  const handlePreset = (daysAgo: number | null) => {
    if (daysAgo === null) {
      setStartDate('');
      setEndDate('');
      setAppliedStartDate('');
      setAppliedEndDate('');
      return;
    }
    const start = offsetDateIso(daysAgo);
    const end = getTodayIsoDate();
    setStartDate(start);
    setEndDate(end);
    setAppliedStartDate(start);
    setAppliedEndDate(end);
  };

  const isDark = theme === 'dark';
  const gridStroke = isDark ? '#1e293b' : '#e2e8f0';
  const axisTickColor = isDark ? '#94a3b8' : '#64748b';
  const tooltipStyle = {
    backgroundColor: isDark ? '#0f172a' : '#ffffff',
    borderColor: isDark ? '#334155' : '#e2e8f0',
    borderRadius: '0.5rem',
    fontSize: '0.75rem',
    color: isDark ? '#f1f5f9' : '#0f172a',
  };

  const hasDateFilter = Boolean(appliedStartDate || appliedEndDate);

  return (
    <div className="space-y-6">
      <PageHeader
        title="Analytics"
        description="Analyze conversion rates, monthly volume, top companies, and job sources."
      />

      {/* Date Filters */}
      <section className="rounded-lg border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-col gap-3 lg:flex-row lg:items-end lg:justify-between">
          <div className="flex flex-wrap items-end gap-3">
            <div>
              <label
                htmlFor="analytics-start"
                className="block text-xs font-medium text-slate-600 dark:text-slate-400"
              >
                Start date
              </label>
              <input
                id="analytics-start"
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                className="mt-1 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              />
            </div>

            <div>
              <label
                htmlFor="analytics-end"
                className="block text-xs font-medium text-slate-600 dark:text-slate-400"
              >
                End date
              </label>
              <input
                id="analytics-end"
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                className="mt-1 rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
              />
            </div>

            <button
              type="button"
              onClick={handleApplyFilter}
              className="rounded-md bg-indigo-600 px-3.5 py-2 text-xs font-medium text-white hover:bg-indigo-700"
            >
              Apply
            </button>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => handlePreset(30)}
              className="rounded-md border border-slate-300 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              Last 30 days
            </button>
            <button
              type="button"
              onClick={() => handlePreset(90)}
              className="rounded-md border border-slate-300 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              Last 90 days
            </button>
            <button
              type="button"
              onClick={() => handlePreset(180)}
              className="rounded-md border border-slate-300 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              Last 6 months
            </button>
            <button
              type="button"
              onClick={() => handlePreset(null)}
              className="rounded-md border border-slate-300 px-2.5 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800"
            >
              All time
            </button>
          </div>
        </div>
      </section>

      {error && <Alert variant="error" message={error} onDismiss={() => setError(null)} />}

      {loading ? (
        <LoadingSpinner label="Calculating analytics..." />
      ) : !data ? null : (
        <>
          {/* KPI Cards */}
          <section className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-lg border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
                Total applications
              </p>
              <p className="mt-2 text-2xl font-semibold text-slate-900 dark:text-slate-100">
                {data.totalApplications}
              </p>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {hasDateFilter ? 'In selected date range' : 'Across all time'}
              </p>
            </div>

            <div className="rounded-lg border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
                Interview conversion rate
              </p>
              <p className="mt-2 text-2xl font-semibold text-indigo-600 dark:text-indigo-400">
                {data.interviewConversionRate.toFixed(1)}%
              </p>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {data.interviewedApplications} of {data.totalApplications} reached interviews
              </p>
            </div>

            <div className="rounded-lg border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
                Offer conversion rate
              </p>
              <p className="mt-2 text-2xl font-semibold text-emerald-600 dark:text-emerald-400">
                {data.offerConversionRate.toFixed(1)}%
              </p>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {data.offerApplications} of {data.totalApplications} received offers
              </p>
            </div>

            <div className="rounded-lg border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
              <p className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
                Rejection rate
              </p>
              <p className="mt-2 text-2xl font-semibold text-red-600 dark:text-red-400">
                {data.rejectionRate.toFixed(1)}%
              </p>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {data.rejectedApplications} of {data.totalApplications} marked rejected
              </p>
            </div>
          </section>

          {data.totalApplications === 0 ? (
            <EmptyState
              icon={<BarChart3 className="h-5 w-5" />}
              title={
                hasDateFilter
                  ? 'No applications in this date range'
                  : 'No application data to analyze yet'
              }
              description={
                hasDateFilter
                  ? 'Try expanding your date filter or switch back to All time.'
                  : 'Add job applications to see monthly trends, company breakdowns, and source effectiveness.'
              }
              action={
                hasDateFilter ? (
                  <button
                    type="button"
                    onClick={() => handlePreset(null)}
                    className="rounded-md border border-slate-300 bg-white px-4 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
                  >
                    Show all time
                  </button>
                ) : (
                  <Link
                    to="/applications/new"
                    className="inline-flex items-center gap-2 rounded-md bg-indigo-600 px-4 py-2 text-sm font-medium text-white hover:bg-indigo-700"
                  >
                    <Plus className="h-4 w-4" />
                    <span>Add application</span>
                  </Link>
                )
              }
            />
          ) : (
            <>
              {/* Monthly Trends */}
              <section className="rounded-lg border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
                <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                  Monthly application trends
                </h2>
                <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                  Applications submitted per month
                </p>
                <div className="mt-4 h-64 w-full">
                  <ResponsiveContainer width="100%" height="100%">
                    <LineChart
                      data={data.monthlyTrends}
                      margin={{ top: 8, right: 16, left: -16, bottom: 4 }}
                    >
                      <CartesianGrid strokeDasharray="3 3" stroke={gridStroke} vertical={false} />
                      <XAxis
                        dataKey="label"
                        tick={{ fontSize: 11, fill: axisTickColor }}
                        axisLine={{ stroke: gridStroke }}
                        tickLine={false}
                      />
                      <YAxis
                        allowDecimals={false}
                        tick={{ fontSize: 11, fill: axisTickColor }}
                        axisLine={false}
                        tickLine={false}
                      />
                      <Tooltip contentStyle={tooltipStyle} />
                      <Line
                        type="monotone"
                        dataKey="count"
                        name="Applications"
                        stroke="#4f46e5"
                        strokeWidth={2}
                        dot={{ r: 3 }}
                      />
                    </LineChart>
                  </ResponsiveContainer>
                </div>
              </section>

              {/* Company Distribution & Job Source Analysis */}
              <section className="grid gap-6 lg:grid-cols-2">
                <div className="rounded-lg border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
                  <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                    Company-wise distribution
                  </h2>
                  <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                    Top companies by application count
                  </p>
                  <div className="mt-4 h-64 w-full">
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart
                        data={data.companyDistribution}
                        layout="vertical"
                        margin={{ top: 4, right: 16, left: 16, bottom: 4 }}
                      >
                        <CartesianGrid
                          strokeDasharray="3 3"
                          stroke={gridStroke}
                          horizontal={false}
                        />
                        <XAxis
                          type="number"
                          allowDecimals={false}
                          tick={{ fontSize: 11, fill: axisTickColor }}
                          axisLine={{ stroke: gridStroke }}
                          tickLine={false}
                        />
                        <YAxis
                          type="category"
                          dataKey="name"
                          width={110}
                          tick={{ fontSize: 11, fill: axisTickColor }}
                          axisLine={false}
                          tickLine={false}
                        />
                        <Tooltip contentStyle={tooltipStyle} />
                        <Bar
                          dataKey="count"
                          name="Applications"
                          fill="#2563eb"
                          radius={[0, 4, 4, 0]}
                        />
                      </BarChart>
                    </ResponsiveContainer>
                  </div>
                </div>

                <div className="rounded-lg border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
                  <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                    Job source analysis
                  </h2>
                  <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                    Where your applications originate
                  </p>

                  <div className="mt-4 grid gap-4 sm:grid-cols-2 sm:items-center">
                    <div className="h-56 w-full">
                      <ResponsiveContainer width="100%" height="100%">
                        <PieChart>
                          <Pie
                            data={data.sourceAnalysis}
                            dataKey="count"
                            nameKey="name"
                            innerRadius={45}
                            outerRadius={78}
                            paddingAngle={2}
                          >
                            {data.sourceAnalysis.map((entry, idx) => (
                              <Cell
                                key={entry.name}
                                fill={SOURCE_COLORS[idx % SOURCE_COLORS.length]}
                              />
                            ))}
                          </Pie>
                          <Tooltip contentStyle={tooltipStyle} />
                        </PieChart>
                      </ResponsiveContainer>
                    </div>

                    <div className="space-y-2">
                      {data.sourceAnalysis.map((item, idx) => (
                        <div
                          key={item.name}
                          className="flex items-center justify-between text-sm"
                        >
                          <div className="flex min-w-0 items-center gap-2">
                            <span
                              className="h-2.5 w-2.5 shrink-0 rounded-full"
                              style={{
                                backgroundColor: SOURCE_COLORS[idx % SOURCE_COLORS.length],
                              }}
                            />
                            <span className="truncate text-slate-700 dark:text-slate-300">
                              {item.name}
                            </span>
                          </div>
                          <span className="ml-2 shrink-0 text-xs font-medium text-slate-500 dark:text-slate-400">
                            {item.count} ({item.percentage.toFixed(1)}%)
                          </span>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              </section>
            </>
          )}
        </>
      )}
    </div>
  );
}
