import api from './api';
import type { Company, CompanyWithProcess, CompanyFilters, CompensationStats, InterviewExperience, RoundStats } from '../types';

// The API stores typical roles as "SDE,PM"; the UI wants a list.
type ApiCompany = Omit<Company, 'typicalRoles' | 'avgSuccessRate'> & { typicalRoles: string | null; avgSuccessRate: number | null };
const toCompany = (c: ApiCompany): Company => ({
  ...c,
  typicalRoles: c.typicalRoles ? c.typicalRoles.split(',').map(r => r.trim()).filter(Boolean) : [],
  avgSuccessRate: c.avgSuccessRate ?? 0,
});

/** Case-insensitive match on name, sector or any typical role. */
export const matchesCompany = (c: Company, q: string) => {
  const needle = q.trim().toLowerCase();
  return c.name.toLowerCase().includes(needle)
    || !!c.sector?.toLowerCase().includes(needle)
    || c.typicalRoles.some(r => r.toLowerCase().includes(needle));
};

export const companyService = {
  // ponytail: one campus has tens of companies, so fetch them all and filter/sort here;
  // move search/sort to the API's query params if the list grows past a few hundred.
  async getCompanies(filters?: CompanyFilters): Promise<Company[]> {
    const res = await api.get('/companies', { params: { size: 100 } });
    let result: Company[] = (res.data.data as ApiCompany[]).map(toCompany);

    if (filters?.search) {
      const q = filters.search.toLowerCase();
      result = result.filter(c => matchesCompany(c, q));
    }
    if (filters?.sector && filters.sector !== 'all') {
      result = result.filter(c => c.sector === filters.sector);
    }
    if (filters?.sortBy) {
      result.sort((a, b) => {
        let cmp = 0;
        switch (filters.sortBy) {
          case 'name': cmp = a.name.localeCompare(b.name); break;
          case 'successRate': cmp = a.avgSuccessRate - b.avgSuccessRate; break;
          case 'totalApplications': cmp = a.totalApplications - b.totalApplications; break;
        }
        return filters.sortOrder === 'desc' ? -cmp : cmp;
      });
    }
    return result;
  },

  async getCompanyById(id: number): Promise<CompanyWithProcess> {
    const [company, experiences, roundStats] = await Promise.all([
      api.get(`/companies/${id}`),
      api.get(`/companies/${id}/experiences`),
      api.get(`/companies/${id}/round-stats`),
    ]);
    const stats: RoundStats[] = roundStats.data.data;
    return {
      ...toCompany(company.data.data),
      recentExperiences: experiences.data.data as InterviewExperience[],
      roundStats: stats,
      // The process is what students actually went through, built from their logged rounds
      currentProcess: stats.length === 0 ? null : {
        id,
        companyId: id,
        academicYear: '',
        semester: '',
        rounds: stats.map(r => ({
          roundNumber: r.roundNumber,
          roundType: r.roundType,
          topics: r.topTopics,
          durationMinutes: 0,
          avgEliminationRate: r.eliminationRate,
        })),
        verifiedCount: stats[0].totalAttempts,
        lastVerifiedAt: null,
        isCurrent: true,
      },
    };
  },

  async getCompensation(id: number): Promise<CompensationStats> {
    const res = await api.get(`/companies/${id}/compensation`);
    return res.data.data;
  },
};
