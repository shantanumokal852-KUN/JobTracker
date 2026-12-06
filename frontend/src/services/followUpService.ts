import { api } from './api';
import type { FollowUp, FollowUpFilter, FollowUpRequest } from '../types/followUp';

export interface FollowUpListParams {
  filter?: FollowUpFilter;
  applicationId?: number;
}

export const followUpService = {
  async list(params: FollowUpListParams = {}): Promise<FollowUp[]> {
    const query: Record<string, string | number> = {};
    if (params.filter) {
      query.filter = params.filter;
    }
    if (params.applicationId !== undefined) {
      query.applicationId = params.applicationId;
    }
    const { data } = await api.get<FollowUp[]>('/follow-ups', { params: query });
    return data;
  },

  async create(payload: FollowUpRequest): Promise<FollowUp> {
    const { data } = await api.post<FollowUp>('/follow-ups', payload);
    return data;
  },

  async update(id: number | string, payload: FollowUpRequest): Promise<FollowUp> {
    const { data } = await api.put<FollowUp>(`/follow-ups/${id}`, payload);
    return data;
  },

  async updateCompletion(id: number | string, completed: boolean): Promise<FollowUp> {
    const { data } = await api.patch<FollowUp>(`/follow-ups/${id}/complete`, { completed });
    return data;
  },

  async remove(id: number | string): Promise<void> {
    await api.delete(`/follow-ups/${id}`);
  },
};
