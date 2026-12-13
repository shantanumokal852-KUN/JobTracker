import axios, { AxiosError, InternalAxiosRequestConfig } from 'axios';
import type { ApiErrorResponse, AuthResponse } from '../types/auth';

const LEGACY_ACCESS_TOKEN_KEY = 'jobtracker_access_token';
const LEGACY_REFRESH_TOKEN_KEY = 'jobtracker_refresh_token';
const SESSION_HINT_KEY = 'jobtracker_has_session';

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1';

// Access token lives strictly in JS memory; the refresh token stays in an HttpOnly cookie.
let inMemoryAccessToken: string | null = null;

function clearLegacyTokenStorage(): void {
  if (typeof localStorage === 'undefined') return;
  localStorage.removeItem(LEGACY_ACCESS_TOKEN_KEY);
  localStorage.removeItem(LEGACY_REFRESH_TOKEN_KEY);
}

clearLegacyTokenStorage();

export const tokenStorage = {
  getAccessToken: (): string | null => inMemoryAccessToken,
  hasSessionHint: (): boolean =>
    typeof localStorage !== 'undefined' && localStorage.getItem(SESSION_HINT_KEY) === '1',
  setAccessToken: (accessToken: string): void => {
    inMemoryAccessToken = accessToken;
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(SESSION_HINT_KEY, '1');
    }
  },
  clear: (): void => {
    inMemoryAccessToken = null;
    if (typeof localStorage !== 'undefined') {
      localStorage.removeItem(SESSION_HINT_KEY);
    }
    clearLegacyTokenStorage();
  },
};

type UnauthorizedHandler = () => void;
let unauthorizedHandler: UnauthorizedHandler | null = null;

export function setUnauthorizedHandler(handler: UnauthorizedHandler | null): void {
  unauthorizedHandler = handler;
}

const AXIOS_DEFAULTS = {
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  withCredentials: true,
  withXSRFToken: true,
  xsrfCookieName: 'XSRF-TOKEN',
  xsrfHeaderName: 'X-XSRF-TOKEN',
  timeout: 15000,
};

export const api = axios.create(AXIOS_DEFAULTS);

const refreshClient = axios.create(AXIOS_DEFAULTS);

function hasCsrfCookie(): boolean {
  return (
    typeof document !== 'undefined' &&
    document.cookie.split('; ').some((entry) => entry.startsWith('XSRF-TOKEN='))
  );
}

export async function ensureCsrfCookie(): Promise<void> {
  if (!hasCsrfCookie()) {
    await refreshClient.get('/auth/csrf');
  }
}

api.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const token = tokenStorage.getAccessToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

interface RetryableRequestConfig extends InternalAxiosRequestConfig {
  _retry?: boolean;
}

// Single-flight lock ensures concurrent 401 responses or bootstrap calls trigger only one refresh.
let activeRefreshPromise: Promise<string | null> | null = null;

export async function refreshAccessToken(): Promise<string | null> {
  if (!activeRefreshPromise) {
    activeRefreshPromise = (async () => {
      await ensureCsrfCookie();
      const res = await refreshClient.post<AuthResponse>('/auth/refresh', {});
      tokenStorage.setAccessToken(res.data.accessToken);
      return res.data.accessToken;
    })()
      .catch(() => {
        tokenStorage.clear();
        return null;
      })
      .finally(() => {
        activeRefreshPromise = null;
      });
  }

  return activeRefreshPromise;
}

const AUTH_SKIP_REFRESH_PATHS = ['/auth/login', '/auth/register', '/auth/refresh', '/auth/logout', '/auth/csrf'];

api.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const originalRequest = error.config as RetryableRequestConfig | undefined;
    const status = error.response?.status;
    const url = originalRequest?.url ?? '';

    const shouldSkipRefresh = AUTH_SKIP_REFRESH_PATHS.some((path) => url.includes(path));

    if (status === 401 && originalRequest && !originalRequest._retry && !shouldSkipRefresh) {
      originalRequest._retry = true;
      const newToken = await refreshAccessToken();
      if (newToken) {
        originalRequest.headers.Authorization = `Bearer ${newToken}`;
        return api(originalRequest);
      }
      unauthorizedHandler?.();
    }

    return Promise.reject(error);
  }
);

export function extractErrorMessage(error: unknown, fallback = 'Something went wrong. Please try again.'): string {
  if (axios.isAxiosError<ApiErrorResponse>(error)) {
    const data = error.response?.data;
    if (data?.fieldErrors && Object.keys(data.fieldErrors).length > 0) {
      const firstFieldMsg = Object.values(data.fieldErrors)[0];
      if (firstFieldMsg) return firstFieldMsg;
    }
    if (data?.message) {
      return data.message;
    }
    if (error.message) {
      return error.message;
    }
  }
  return fallback;
}

export function extractFieldErrors(error: unknown): Record<string, string> {
  if (axios.isAxiosError<ApiErrorResponse>(error)) {
    return error.response?.data?.fieldErrors ?? {};
  }
  return {};
}
