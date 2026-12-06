import { api } from './api';
import type { Goal, GoalRequest } from '../types/goal';

export const goalService = {
  async list(): Promise<Goal[]> {
    const { data } = await api.get<Goal[]>('/goals');
    return data;
  },

  async create(payload: GoalRequest): Promise<Goal> {
    const { data } = await api.post<Goal>('/goals', payload);
    return data;
  },

  async update(id: number | string, payload: GoalRequest): Promise<Goal> {
    const { data } = await api.put<Goal>(`/goals/${id}`, payload);
    return data;
  },

  async remove(id: number | string): Promise<void> {
    await api.delete(`/goals/${id}`);
  },
};
