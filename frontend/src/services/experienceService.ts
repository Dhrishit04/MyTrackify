import api from './api';
import type { ApplicationJourney, LogExperienceRequest, SearchParams, SearchResult } from '../types';

export const experienceService = {
  async logExperience(data: LogExperienceRequest): Promise<{ message: string }> {
    const res = await api.post('/experiences', data);
    return { message: res.data.message };
  },

  async getMyJourneys(): Promise<ApplicationJourney[]> {
    const res = await api.get('/experiences/mine');
    return res.data.data;
  },

  /** One vote per student; voting again is a no-op on the server. */
  async setHelpful(experienceId: number, helpful: boolean): Promise<{ helpfulCount: number }> {
    const res = helpful
      ? await api.post(`/experiences/${experienceId}/helpful`)
      : await api.delete(`/experiences/${experienceId}/helpful`);
    return res.data.data;
  },

  async search(params: SearchParams): Promise<SearchResult> {
    // Repeat topic=A&topic=B, which Spring binds to a list
    const res = await api.get('/experiences/search', { params, paramsSerializer: { indexes: null } });
    return res.data.data;
  },
};
