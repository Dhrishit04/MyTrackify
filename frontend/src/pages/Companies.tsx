import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Search, SlidersHorizontal, Building2, Grid3X3, List } from 'lucide-react';
import CompanyCard from '../components/company/CompanyCard';
import { companyService } from '../services/companyService';
import { studentService } from '../services/studentService';
import type { Company, CompanyFilters } from '../types';
import Reveal from '../components/common/Reveal';
import Select from '../components/common/Select';

// 'saved' is a pseudo-sector: the student's bookmarked companies
const sectors = ['all', 'saved', 'Product', 'Service', 'Trading', 'Consulting'];
const sortOptions = [
  { value: 'name', label: 'Name' },
  { value: 'successRate', label: 'Success Rate' },
  { value: 'totalApplications', label: 'Most Applied' },
];

export default function Companies() {
  const [searchParams] = useSearchParams();
  const urlSearch = searchParams.get('search') ?? '';
  const [companies, setCompanies] = useState<Company[]>([]);
  const [savedIds, setSavedIds] = useState<Set<number>>(new Set());
  const [filters, setFilters] = useState<CompanyFilters>({
    search: urlSearch,
    sector: 'all',
    sortBy: 'name',
    sortOrder: 'asc',
  });
  const [viewMode, setViewMode] = useState<'grid' | 'list'>('grid');
  const [isLoadingCompanies, setIsLoadingCompanies] = useState(true);
  const containerRef = useRef<HTMLDivElement>(null);

  // The header search can change ?search= while this page is open: follow it
  const [prevUrlSearch, setPrevUrlSearch] = useState(urlSearch);
  if (prevUrlSearch !== urlSearch) {
    setPrevUrlSearch(urlSearch);
    setFilters(prev => ({ ...prev, search: urlSearch }));
  }

  useEffect(() => {
    studentService.getSavedCompanyIds().then(ids => setSavedIds(new Set(ids))).catch(() => {});
  }, []);

  useEffect(() => {
    let cancelled = false;
    const fetchCompanies = async () => {
      const data = await companyService.getCompanies({ ...filters, sector: filters.sector === 'saved' ? 'all' : filters.sector });
      if (!cancelled) {
        setCompanies(data);
        setIsLoadingCompanies(false);
      }
    };
    fetchCompanies();
    return () => { cancelled = true; };
  }, [filters]);


  const visible = filters.sector === 'saved' ? companies.filter(c => savedIds.has(c.id)) : companies;

  const updateFilter = (key: keyof CompanyFilters, value: string) => {
    setFilters(prev => ({ ...prev, [key]: value }));
  };

  return (
    <div ref={containerRef} className="space-y-6 animate-fade-in relative" style={{ willChange: 'transform' }}>

      {/* Header */}
      <Reveal delay={0} className="relative z-10">
        <div>
          <h1 className="text-xl font-semibold tracking-tight text-white flex items-center gap-2 animate-slide-up">
            <Building2 className="w-5 h-5 text-surface-400" />
            Company Library
          </h1>
          <p className="text-surface-400 mt-1 animate-fade-in" style={{ animationDelay: '200ms', animationFillMode: 'both' }}>Browse company processes, success rates, and interview experiences</p>
        </div>
      </Reveal>

      {/* Filters Bar */}
      <Reveal delay={100}>
        <div className="glass rounded-lg p-4 border border-white/5 relative overflow-hidden group">
          <div className="flex flex-col md:flex-row gap-4 relative z-10">
            {/* Search */}
            <div className="relative flex-1">
              <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-surface-400 group-focus-within:text-primary-400 transition-colors" />
              <input
                type="text"
                value={filters.search}
                onChange={(e) => updateFilter('search', e.target.value)}
                placeholder="Search companies..."
                className="input-dark w-full pl-10 pr-4 py-2.5 rounded-md text-sm"
                id="companies-search"
              />
            </div>

            {/* Sector Filter */}
            <div className="flex items-center gap-2">
              <SlidersHorizontal className="w-4 h-4 text-surface-400 hidden md:block" />
              <div className="flex gap-1.5 flex-wrap">
                {sectors.map((sector) => (
                  <button
                    key={sector}
                    onClick={() => updateFilter('sector', sector)}
                    className={`px-3 py-1.5 rounded-full text-xs font-medium transition-all ${
                      filters.sector === sector
                        ? 'bg-primary-600/30 text-primary-300 border border-primary-500/30'
                        : 'bg-white/[0.05] text-surface-300 border border-white/5 hover:bg-white/[0.08] hover:border-white/10'
                    }`}
                    id={`filter-sector-${sector}`}
                  >
                    {sector === 'all' ? 'All Sectors' : sector === 'saved' ? `Saved (${savedIds.size})` : sector}
                  </button>
                ))}
              </div>
            </div>

            {/* Sort & View */}
            <div className="flex items-center gap-2">
              <Select
                value={filters.sortBy ?? ''}
                onChange={(v) => updateFilter('sortBy', v)}
                className="px-3 py-2.5 text-xs"
                id="companies-sort"
                aria-label="Sort companies"
                options={sortOptions}
              />

              <div className="flex bg-white/[0.05] rounded-full p-0.5 border border-white/5">
                <button
                  onClick={() => setViewMode('grid')}
                  className={`p-1.5 rounded-full transition-colors ${viewMode === 'grid' ? 'bg-primary-600/30 text-primary-300' : 'text-surface-400 hover:text-surface-200'}`}
                  id="view-grid"
                >
                  <Grid3X3 className="w-4 h-4" />
                </button>
                <button
                  onClick={() => setViewMode('list')}
                  className={`p-1.5 rounded-full transition-colors ${viewMode === 'list' ? 'bg-primary-600/30 text-primary-300' : 'text-surface-400 hover:text-surface-200'}`}
                  id="view-list"
                >
                  <List className="w-4 h-4" />
                </button>
              </div>
            </div>
          </div>
        </div>
      </Reveal>

      {/* Results count */}
      <Reveal delay={200} className="relative z-10">
        <p className="text-sm text-surface-400 animate-fade-in" style={{ animationDelay: '200ms', animationFillMode: 'both' }}>{visible.length} {visible.length === 1 ? 'company' : 'companies'} found</p>
      </Reveal>

      {/* Company Grid */}
      <Reveal delay={300}>
        {isLoadingCompanies ? (
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
            {[...Array(6)].map((_, i) => (
              <Reveal key={i} delay={i * 50} className="h-64 rounded-lg shimmer">
                <div className="h-full w-full" />
              </Reveal>
            ))}
          </div>
        ) : visible.length === 0 ? (
          <div className="text-center py-16 animate-fade-in">
            <Building2 className="w-12 h-12 text-surface-600 mx-auto mb-3" />
            <p className="text-surface-400">{filters.sector === 'saved' && !filters.search
              ? 'No saved companies yet. Use Save on a company page to follow it.'
              : 'No companies match your search'}</p>
          </div>
        ) : (
          <div className={viewMode === 'grid'
            ? 'grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5'
            : 'space-y-4'
          }>
            {visible.map((company, index) => (
              <Reveal key={company.id} delay={index * 50} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
                <CompanyCard company={company} index={index} saved={savedIds.has(company.id)} />
              </Reveal>
            ))}
          </div>
        )}
      </Reveal>
    </div>
  );
}
