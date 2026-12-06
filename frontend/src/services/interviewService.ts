import { api } from './api';
import type {
  Interview,
  InterviewFilter,
  InterviewOutcome,
  InterviewRequest,
} from '../types/interview';

export interface InterviewListParams {
  filter?: InterviewFilter;
  applicationId?: number;
}

export const interviewService = {
  async list(params: InterviewListParams = {}): Promise<Interview[]> {
    const query: Record<string, string | number> = {};
    if (params.filter) {
      query.filter = params.filter;
    }
    if (params.applicationId !== undefined) {
      query.applicationId = params.applicationId;
    }
    const { data } = await api.get<Interview[]>('/interviews', { params: query });
    return data;
  },

  async getById(id: number | string): Promise<Interview> {
    const { data } = await api.get<Interview>(`/interviews/${id}`);
    return data;
  },

  async create(payload: InterviewRequest): Promise<Interview> {
    const { data } = await api.post<Interview>('/interviews', payload);
    return data;
  },

  async update(id: number | string, payload: InterviewRequest): Promise<Interview> {
    const { data } = await api.put<Interview>(`/interviews/${id}`, payload);
    return data;
  },

  async updateOutcome(
    id: number | string,
    outcome: InterviewOutcome,
    notes?: string | null
  ): Promise<Interview> {
    const { data } = await api.patch<Interview>(`/interviews/${id}/outcome`, {
      outcome,
      ...(notes !== undefined ? { notes } : {}),
    });
    return data;
  },

  async remove(id: number | string): Promise<void> {
    await api.delete(`/interviews/${id}`);
  },
};
