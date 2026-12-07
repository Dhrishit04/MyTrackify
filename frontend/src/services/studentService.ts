import api from './api';
import type { NotificationFeed, StudentProfile, UpdateProfileRequest } from '../types';

export const studentService = {
  async getMe(): Promise<StudentProfile> {
    const res = await api.get('/students/me');
    return res.data.data;
  },

  async updateMe(data: UpdateProfileRequest): Promise<StudentProfile> {
    const res = await api.put('/students/me', data);
    return res.data.data;
  },

  async getSavedCompanyIds(): Promise<number[]> {
    const res = await api.get('/students/me/saved-companies');
    return res.data.data;
  },

  async setCompanySaved(companyId: number, saved: boolean): Promise<void> {
    if (saved) await api.put(`/students/me/saved-companies/${companyId}`);
    else await api.delete(`/students/me/saved-companies/${companyId}`);
  },

  async getNotifications(): Promise<NotificationFeed> {
    const res = await api.get('/students/me/notifications');
    return res.data.data;
  },

  async markNotificationsRead(): Promise<void> {
    await api.post('/students/me/notifications/read');
  },
};
