import { useEffect, useMemo, useState } from 'react';
import { Search, X } from 'lucide-react';
import { applicationService } from '../../services/applicationService';
import type { JobApplication } from '../../types/application';
import {
  mergeUniqueApplicationOptions,
  type ApplicationOptionSummary,
} from '../../utils/applicationQueryParams';

interface ApplicationSelectProps {
  id: string;
  value: string;
  onChange: (value: string) => void;
  initialApplications: JobApplication[];
  totalApplications?: number;
  lockedApplicationId?: number;
  fallbackOption?: ApplicationOptionSummary | null;
  error?: string;
}

const INPUT_CLASS =
  'mt-1 block w-full rounded-md border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100';

const INITIAL_PAGE_SIZE = 100;
const SEARCH_PAGE_SIZE = 50;

export function ApplicationSelect({
  id,
  value,
  onChange,
  initialApplications,
  totalApplications,
  lockedApplicationId,
  fallbackOption,
  error,
}: ApplicationSelectProps) {
  const [searchQuery, setSearchQuery] = useState('');
  const [loadedPages, setLoadedPages] = useState<JobApplication[]>(initialApplications);
  const [lastPageLoaded, setLastPageLoaded] = useState(0);
  const [searchResults, setSearchResults] = useState<JobApplication[] | null>(null);
  const [searching, setSearching] = useState(false);
  const [loadingMore, setLoadingMore] = useState(false);

  const effectiveTotal = totalApplications ?? initialApplications.length;
  const hasMoreServerRecords = effectiveTotal > loadedPages.length;
  const showSearchControls =
    lockedApplicationId === undefined && (hasMoreServerRecords || initialApplications.length > 8);

  useEffect(() => {
    setLoadedPages(initialApplications);
    setLastPageLoaded(0);
    setSearchQuery('');
    setSearchResults(null);
  }, [initialApplications]);

  useEffect(() => {
    if (lockedApplicationId !== undefined) return;
    const trimmed = searchQuery.trim();
    if (!trimmed) {
      setSearchResults(null);
      setSearching(false);
      return;
    }

    if (!hasMoreServerRecords) {
      const lower = trimmed.toLowerCase();
      setSearchResults(
        loadedPages.filter(
          (app) =>
            app.companyName.toLowerCase().includes(lower) ||
            app.jobTitle.toLowerCase().includes(lower)
        )
      );
      return;
    }

    let cancelled = false;
    setSearching(true);
    const timer = window.setTimeout(async () => {
      try {
        const res = await applicationService.list({
          search: trimmed,
          page: 0,
          size: SEARCH_PAGE_SIZE,
          sortDir: 'desc',
        });
        if (!cancelled) {
          setSearchResults(res.content);
        }
      } catch {
        if (!cancelled) {
          const lower = trimmed.toLowerCase();
          setSearchResults(
            loadedPages.filter(
              (app) =>
                app.companyName.toLowerCase().includes(lower) ||
                app.jobTitle.toLowerCase().includes(lower)
            )
          );
        }
      } finally {
        if (!cancelled) {
          setSearching(false);
        }
      }
    }, 250);

    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
  }, [searchQuery, hasMoreServerRecords, loadedPages, lockedApplicationId]);

  const handleLoadMore = async () => {
    if (loadingMore || !hasMoreServerRecords) return;
    setLoadingMore(true);
    try {
      const nextPage = lastPageLoaded + 1;
      const res = await applicationService.list({
        page: nextPage,
        size: INITIAL_PAGE_SIZE,
        sortDir: 'desc',
      });
      setLoadedPages((prev) => mergeUniqueApplicationOptions(prev, res.content) as JobApplication[]);
      setLastPageLoaded(nextPage);
    } finally {
      setLoadingMore(false);
    }
  };

  const visibleOptions = useMemo(() => {
    const base: ApplicationOptionSummary[] = searchResults ?? loadedPages;
    const selectedId = Number(value);
    const extra: ApplicationOptionSummary[] = [];

    if (fallbackOption && !base.some((app) => app.id === fallbackOption.id)) {
      extra.push(fallbackOption);
    }
    if (
      value &&
      !Number.isNaN(selectedId) &&
      !base.some((app) => app.id === selectedId) &&
      !extra.some((app) => app.id === selectedId)
    ) {
      const known = loadedPages.find((app) => app.id === selectedId);
      if (known) {
        extra.push(known);
      }
    }

    return [...extra, ...base];
  }, [searchResults, loadedPages, fallbackOption, value]);

  return (
    <div>
      <label
        htmlFor={id}
        className="block text-sm font-medium text-slate-700 dark:text-slate-300"
      >
        Job application <span className="text-red-600">*</span>
      </label>

      {showSearchControls && (
        <div className="relative mt-1">
          <Search className="pointer-events-none absolute left-2.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search applications by company or role..."
            aria-label="Search job applications"
            className="block w-full rounded-md border border-slate-300 bg-white py-1.5 pl-8 pr-7 text-xs text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500 dark:border-slate-700 dark:bg-slate-950 dark:text-slate-100"
          />
          {searchQuery && (
            <button
              type="button"
              onClick={() => setSearchQuery('')}
              aria-label="Clear application search"
              className="absolute right-2 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600 dark:hover:text-slate-200"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          )}
        </div>
      )}

      <select
        id={id}
        value={value}
        disabled={lockedApplicationId !== undefined}
        onChange={(e) => onChange(e.target.value)}
        className={`${INPUT_CLASS} disabled:bg-slate-100 disabled:opacity-80 dark:disabled:bg-slate-900`}
      >
        <option value="">Select an application</option>
        {visibleOptions.map((app) => (
          <option key={app.id} value={app.id}>
            {app.companyName} — {app.jobTitle}
          </option>
        ))}
      </select>

      {showSearchControls && (
        <div className="mt-1 flex items-center justify-between text-xs text-slate-500 dark:text-slate-400">
          <span>
            {searching
              ? 'Searching applications...'
              : searchResults !== null
                ? `${visibleOptions.length} matching application${visibleOptions.length === 1 ? '' : 's'}`
                : `Showing ${loadedPages.length} of ${effectiveTotal} applications`}
          </span>
          {searchResults === null && hasMoreServerRecords && (
            <button
              type="button"
              disabled={loadingMore}
              onClick={() => void handleLoadMore()}
              className="font-medium text-indigo-600 hover:underline disabled:opacity-50 dark:text-indigo-400"
            >
              {loadingMore ? 'Loading...' : 'Load more'}
            </button>
          )}
        </div>
      )}

      {error && <p className="mt-1 text-xs text-red-600 dark:text-red-400">{error}</p>}
    </div>
  );
}
