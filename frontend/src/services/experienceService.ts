import api from './api';
import type { ApplicationJourney, LogExperienceRequest } from '../types';

export const experienceService = {
  async logExperience(data: LogExperienceRequest): Promise<{ message: string }> {
    const res = await api.post('/experiences', data);
    return { message: res.data.message };
  },

  async getMyJourneys(): Promise<ApplicationJourney[]> {
    const res = await api.get('/experiences/mine');
    return res.data.data;
  },

  async upvoteExperience(experienceId: number): Promise<{ helpfulCount: number }> {
    const res = await api.post(`/experiences/${experienceId}/helpful`);
    return res.data.data;
  },
};
