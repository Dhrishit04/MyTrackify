import api from './api';
import type { DashboardStats, ReadinessAnalysis } from '../types';

export const analyticsService = {
  async getDashboardStats(): Promise<DashboardStats> {
    const res = await api.get('/analytics/dashboard');
    return res.data.data;
  },

  async getReadiness(companyId: number): Promise<ReadinessAnalysis> {
    const res = await api.get('/analytics/readiness', { params: { companyId } });
    return res.data.data;
  },
};
