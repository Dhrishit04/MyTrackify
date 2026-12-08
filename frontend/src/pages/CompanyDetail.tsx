import { useEffect, useState } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { ArrowLeft, Globe, MapPin, Calendar, Users, Trophy, TrendingUp, Bookmark } from 'lucide-react';
import ProcessTimeline from '../components/company/ProcessTimeline';
import ExperienceCard from '../components/company/ExperienceCard';
import SuccessRateChart from '../components/analytics/SuccessRateChart';
import CompensationCard from '../components/company/CompensationCard';
import { basedOn } from '../utils/trust';
import Badge from '../components/common/Badge';
import { companyService } from '../services/companyService';
import { studentService } from '../services/studentService';
import type { CompanyWithProcess } from '../types';

export default function CompanyDetail() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [company, setCompany] = useState<CompanyWithProcess | null>(null);
  const [loading, setLoading] = useState(true);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    if (!id) return;
    studentService.getSavedCompanyIds().then(ids => setSaved(ids.includes(parseInt(id)))).catch(() => {});
    companyService.getCompanyById(parseInt(id))
      .then(setCompany)
      .catch(() => setCompany(null))
      .finally(() => setLoading(false));
  }, [id]);

  // Optimistic toggle; roll back if the server refuses
  const toggleSaved = () => {
    if (!company) return;
    const next = !saved;
    setSaved(next);
    studentService.setCompanySaved(company.id, next).catch(() => setSaved(!next));
  };

  if (loading) {
    return (
      <div className="space-y-6">
        <div className="h-48 rounded-lg shimmer" />
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="h-96 rounded-lg shimmer" />
          <div className="h-96 rounded-lg shimmer" />
        </div>
      </div>
    );
  }

  if (!company) {
    return (
      <div className="text-center py-20">
        <p className="text-surface-400 text-lg">Company not found</p>
        <button onClick={() => navigate('/companies')} className="mt-4 text-primary-400 hover:text-primary-300 text-sm">
          ← Back to Companies
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-6 animate-fade-in">
      {/* Back button */}
      <button
        onClick={() => navigate('/companies')}
        className="flex items-center gap-2 text-sm text-surface-400 hover:text-surface-200 transition-colors"
        id="back-to-companies"
      >
        <ArrowLeft className="w-4 h-4" />
        Back to Companies
      </button>

      {/* Company Header */}
      <div className="glass rounded-lg p-6 border border-white/5 relative overflow-hidden">

        <div className="relative z-10 flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div className="flex items-center gap-4">
            <div className="w-16 h-16 shrink-0 rounded-md border border-surface-700 bg-surface-800 flex items-center justify-center font-mono text-2xl text-surface-100">{company.name.charAt(0)}</div>
            <div>
              <div className="flex items-center gap-3">
                <h1 className="text-xl font-semibold tracking-tight text-white">{company.name}</h1>
                <Badge variant="sector" size="md">{company.sector}</Badge>
              </div>
              <div className="flex items-center gap-4 mt-1 text-sm text-surface-400">
                <span className="flex items-center gap-1"><MapPin className="w-3.5 h-3.5" />{company.headquartersLocation}</span>
                <span className="flex items-center gap-1"><Calendar className="w-3.5 h-3.5" />{company.visitFrequency}</span>
                <a href={company.website} target="_blank" rel="noopener noreferrer" className="flex items-center gap-1 text-primary-400 hover:text-primary-300">
                  <Globe className="w-3.5 h-3.5" />Website
                </a>
              </div>
            </div>
          </div>

          <button
            onClick={toggleSaved}
            aria-pressed={saved}
            title={saved ? 'Saved: you will be notified about new experiences' : 'Save to get notified about new experiences'}
            className={`flex items-center gap-2 px-4 py-2.5 rounded-full border text-sm font-medium transition-all ${
              saved
                ? 'bg-primary-600/20 border-primary-500/30 text-primary-300'
                : 'border-white/10 text-surface-300 hover:bg-white/[0.06]'
            }`}
            id="save-company"
          >
            <Bookmark className={`w-4 h-4 ${saved ? 'fill-current' : ''}`} />
            {saved ? 'Saved' : 'Save'}
          </button>
        </div>

        {/* Quick Stats */}
        <div className="relative z-10 grid grid-cols-2 md:grid-cols-4 gap-4 mt-6 pt-6 border-t border-white/5">
          <div>
            <p className="text-xs text-surface-400 flex items-center gap-1"><Users className="w-3 h-3" />Applications</p>
            <p className="text-xl font-semibold text-white mt-0.5">{company.totalApplications}</p>
          </div>
          <div>
            <p className="text-xs text-surface-400 flex items-center gap-1"><Trophy className="w-3 h-3" />Offers</p>
            <p className="text-xl font-semibold text-white mt-0.5">{company.totalOffers}</p>
          </div>
          <div>
            <p className="text-xs text-surface-400 flex items-center gap-1"><TrendingUp className="w-3 h-3" />Success Rate</p>
            <p className="text-xl font-semibold text-white mt-0.5">
              {company.totalApplications === 0 ? '—' : `${company.avgSuccessRate}%`}
            </p>
            <p className="text-[11px] text-surface-500 mt-0.5">
              {company.totalApplications === 0 ? 'No applications logged yet' : basedOn(company.totalApplications, 'application')}
            </p>
          </div>
          <div>
            <p className="text-xs text-surface-400">Listed CTC</p>
            <p className="text-xl font-semibold text-gradient mt-0.5">{company.avgCtcRange}</p>
          </div>
        </div>

        {/* Roles */}
        <div className="relative z-10 flex flex-wrap gap-2 mt-4">
          {company.typicalRoles.map((role) => (
            <span key={role} className="text-xs px-3 py-1 bg-white/[0.05] rounded-lg text-surface-300 border border-white/5">
              {role}
            </span>
          ))}
        </div>
      </div>

      {/* Content Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        {/* Left — Process Timeline */}
        <div>
          {company.currentProcess ? (
            <ProcessTimeline
              rounds={company.currentProcess.rounds}
              verifiedCount={company.currentProcess.verifiedCount}
            />
          ) : (
            <div className="glass rounded-lg p-8 border border-white/5 text-center">
              <p className="text-surface-400">No rounds logged yet. The process appears here once students log their interviews.</p>
            </div>
          )}
        </div>

        {/* Right — Round Stats Chart */}
        <div>
          {company.roundStats.length > 0 ? (
            <SuccessRateChart data={company.roundStats} title="Round-by-Round Elimination Rates" />
          ) : (
            <div className="glass rounded-lg p-8 border border-white/5 text-center">
              <p className="text-surface-400">Not enough data for statistics yet</p>
            </div>
          )}
        </div>
      </div>

      <CompensationCard companyId={company.id} />

      {/* Experiences Section */}
      <div>
        <div className="flex items-center justify-between mb-4">
          <h2 className="text-lg font-semibold text-white">
            Recent Experiences ({company.recentExperiences.length} logged)
          </h2>
        </div>

        {company.recentExperiences.length > 0 ? (
          <div className="space-y-4">
            {company.recentExperiences.map((exp, i) => (
              <ExperienceCard key={exp.id} experience={exp} index={i} />
            ))}
          </div>
        ) : (
          <div className="glass rounded-lg p-8 border border-white/5 text-center">
            <p className="text-surface-400">No experiences logged yet. Be the first!</p>
          </div>
        )}
      </div>
    </div>
  );
}
