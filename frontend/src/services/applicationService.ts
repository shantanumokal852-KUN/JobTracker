import { api } from './api';
import type {
  ApplicationListParams,
  ApplicationRequest,
  ApplicationStatus,
  JobApplication,
  PagedResponse,
} from '../types/application';

export const applicationService = {
  async list(params: ApplicationListParams = {}): Promise<PagedResponse<JobApplication>> {
    const query: Record<string, string | number> = {
      page: params.page ?? 0,
      size: params.size ?? 10,
      sortDir: params.sortDir ?? 'desc',
    };

    if (params.status) {
      query.status = params.status;
    }
    if (params.search && params.search.trim().length > 0) {
      query.search = params.search.trim();
    }

    const { data } = await api.get<PagedResponse<JobApplication>>('/applications', { params: query });
    return data;
  },

  async getById(id: number | string): Promise<JobApplication> {
    const { data } = await api.get<JobApplication>(`/applications/${id}`);
    return data;
  },

  async create(payload: ApplicationRequest): Promise<JobApplication> {
    const { data } = await api.post<JobApplication>('/applications', payload);
    return data;
  },

  async update(id: number | string, payload: ApplicationRequest): Promise<JobApplication> {
    const { data } = await api.put<JobApplication>(`/applications/${id}`, payload);
    return data;
  },

  async updateStatus(id: number | string, status: ApplicationStatus): Promise<JobApplication> {
    const { data } = await api.patch<JobApplication>(`/applications/${id}/status`, { status });
    return data;
  },

  async remove(id: number | string): Promise<void> {
    await api.delete(`/applications/${id}`);
  },
};
