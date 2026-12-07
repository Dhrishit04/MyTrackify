import { useNavigate } from 'react-router-dom';
import { Users, Trophy, TrendingUp, ArrowRight, Bookmark } from 'lucide-react';
import Badge from '../common/Badge';
import type { Company } from '../../types';

interface CompanyCardProps {
  company: Company;
  index: number;
  saved?: boolean;
}

export default function CompanyCard({ company, index, saved = false }: CompanyCardProps) {
  const navigate = useNavigate();

  return (
    <div
      onClick={() => navigate(`/companies/${company.id}`)}
      className="group relative overflow-hidden rounded-lg bg-gradient-card border border-white/5 p-6 cursor-pointer card-hover animate-slide-up min-h-[280px] flex flex-col"
      style={{ animationDelay: `${index * 80}ms`, animationFillMode: 'both' }}
      id={`company-card-${company.id}`}
    >

      {/* Header */}
      <div className="flex items-start justify-between mb-4 flex-shrink-0">
        <div className="flex items-center gap-3 min-w-0 flex-1">
          <div className="w-11 h-11 shrink-0 rounded-md border border-surface-700 bg-surface-800 flex items-center justify-center font-mono text-sm text-surface-100">{company.name.charAt(0)}</div>
          <div className="min-w-0">
            <h3 className="flex items-center gap-1.5 text-lg font-semibold text-white group-hover:text-white transition-colors truncate">
              {company.name}
              {saved && <Bookmark className="h-3.5 w-3.5 shrink-0 fill-current text-primary-300" aria-label="Saved" />}
            </h3>
            <p className="text-xs text-surface-400 truncate">{company.headquartersLocation}</p>
          </div>
        </div>
        <Badge variant="sector">{company.sector}</Badge>
      </div>

      {/* Stats Grid */}
      <div className="grid grid-cols-2 gap-3 mb-4 flex-shrink-0">
        <div className="flex items-center gap-2">
          <Users className="w-4 h-4 text-surface-400 flex-shrink-0" />
          <div className="min-w-0">
            <p className="text-xs text-surface-400">Applications</p>
            <p className="text-sm font-semibold text-surface-100 truncate">{company.totalApplications}</p>
          </div>
        </div>
        <div className="flex items-center gap-2">
          <Trophy className="w-4 h-4 text-surface-400 flex-shrink-0" />
          <div className="min-w-0">
            <p className="text-xs text-surface-400">Offers</p>
            <p className="text-sm font-semibold text-surface-100 truncate">{company.totalOffers}</p>
          </div>
        </div>
      </div>

      {/* Success Rate Bar */}
      <div className="mb-4 flex-shrink-0">
        <div className="flex items-center justify-between mb-1.5">
          <span className="text-xs text-surface-400 flex items-center gap-1">
            <TrendingUp className="w-3 h-3 flex-shrink-0" />
            Success Rate
          </span>
          <span className="text-sm font-semibold text-white flex-shrink-0">{company.avgSuccessRate}%</span>
        </div>
        <div className="h-2 bg-surface-800 rounded-full overflow-hidden">
          <div
            className="h-full rounded-full bg-primary-400 transition-all duration-700 ease-out"
            style={{ width: `${Math.min(company.avgSuccessRate, 100)}%` }}
          />
        </div>
      </div>

      {/* Footer */}
      <div className="flex items-center justify-between pt-3 border-t border-white/5 flex-shrink-0 mt-auto">
        <div className="flex flex-wrap gap-1.5 min-w-0 flex-1">
          {company.typicalRoles.slice(0, 2).map((role) => (
            <span key={role} className="text-xs px-2 py-0.5 bg-surface-800/80 rounded-md text-surface-300 whitespace-nowrap">
              {role}
            </span>
          ))}
        </div>
        <span className="text-xs font-medium text-primary-400 flex items-center gap-1 group-hover:gap-2 transition-all flex-shrink-0">
          View Details <ArrowRight className="w-3 h-3" />
        </span>
      </div>
    </div>
  );
}
