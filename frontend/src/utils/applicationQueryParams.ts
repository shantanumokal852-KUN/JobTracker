import type { ApplicationStatus } from '../types/application';

export interface ApplicationListFilterState {
  search: string;
  status: ApplicationStatus | '';
  sortDir: 'asc' | 'desc';
  page: number;
}

const VALID_STATUSES: ReadonlySet<string> = new Set<ApplicationStatus>([
  'SAVED',
  'APPLIED',
  'ASSESSMENT',
  'INTERVIEW',
  'OFFER',
  'REJECTED',
  'WITHDRAWN',
]);

export function parseApplicationQueryParams(
  searchParams: URLSearchParams
): ApplicationListFilterState {
  const search = (searchParams.get('search') ?? '').trim();
  const rawStatus = searchParams.get('status') ?? '';
  const status = VALID_STATUSES.has(rawStatus) ? (rawStatus as ApplicationStatus) : '';
  const sortDir = searchParams.get('sortDir') === 'asc' ? 'asc' : 'desc';

  const rawPage = searchParams.get('page');
  const parsedPage = rawPage !== null ? Number.parseInt(rawPage, 10) : 0;
  const page = Number.isFinite(parsedPage) && parsedPage >= 0 ? parsedPage : 0;

  return { search, status, sortDir, page };
}

export interface ApplicationOptionSummary {
  id: number;
  companyName: string;
  jobTitle: string;
}

export function mergeUniqueApplicationOptions(
  existing: ApplicationOptionSummary[],
  incoming: ApplicationOptionSummary[]
): ApplicationOptionSummary[] {
  const seen = new Set(existing.map((item) => item.id));
  const merged = [...existing];
  for (const item of incoming) {
    if (!seen.has(item.id)) {
      seen.add(item.id);
      merged.push(item);
    }
  }
  return merged;
}

export function buildApplicationQueryParams(
  state: ApplicationListFilterState
): URLSearchParams {
  const params = new URLSearchParams();
  const trimmedSearch = state.search.trim();
  if (trimmedSearch) {
    params.set('search', trimmedSearch);
  }
  if (state.status) {
    params.set('status', state.status);
  }
  if (state.sortDir === 'asc') {
    params.set('sortDir', 'asc');
  }
  if (state.page > 0) {
    params.set('page', String(state.page));
  }
  return params;
}
