import { api } from './api';
import type { AnalyticsData, AnalyticsFilterParams } from '../types/analytics';

export const analyticsService = {
  async getAnalytics(params: AnalyticsFilterParams = {}): Promise<AnalyticsData> {
    const query: Record<string, string> = {};
    if (params.startDate) {
      query.startDate = params.startDate;
    }
    if (params.endDate) {
      query.endDate = params.endDate;
    }
    const { data } = await api.get<AnalyticsData>('/analytics', { params: query });
    return data;
  },
};
