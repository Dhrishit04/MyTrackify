import api from './api';
import type { ApplicationTypeFilter, DashboardStats, PlacementStats, ReadinessAnalysis, RejectionAnalysis } from '../types';

export const analyticsService = {
  async getDashboardStats(type: ApplicationTypeFilter = 'all'): Promise<DashboardStats> {
    const res = await api.get('/analytics/dashboard', { params: type === 'all' ? {} : { type } });
    return res.data.data;
  },

  async getReadiness(companyId: number): Promise<ReadinessAnalysis> {
    const res = await api.get('/analytics/readiness', { params: { companyId } });
    return res.data.data;
  },

  async getRejectionPatterns(): Promise<RejectionAnalysis> {
    const res = await api.get('/analytics/rejection-patterns');
    return res.data.data;
  },

  async getPlacement(): Promise<PlacementStats> {
    const res = await api.get('/analytics/placement');
    return res.data.data;
  },
};
