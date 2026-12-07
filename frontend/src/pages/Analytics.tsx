import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { Target, TrendingUp, AlertTriangle, CheckCircle2, Users, Sparkles } from 'lucide-react';
import SkillRadar from '../components/analytics/SkillRadar';
import { analyticsService } from '../services/analyticsService';
import { companyService } from '../services/companyService';
import type { Company, ReadinessAnalysis } from '../types';
import Reveal from '../components/common/Reveal';
import RevealText from '../components/common/RevealText';
import Select from '../components/common/Select';

export default function Analytics() {
  const [readiness, setReadiness] = useState<ReadinessAnalysis | null>(null);
  const [companies, setCompanies] = useState<Company[]>([]);
  const [selectedCompany, setSelectedCompany] = useState<number | null>(null);
  const [isLoadingReadiness, setIsLoadingReadiness] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    companyService.getCompanies({ search: '', sector: 'all', sortBy: 'name', sortOrder: 'asc' })
      .then(list => {
        setCompanies(list);
        setSelectedCompany(list[0]?.id ?? null);
        if (list.length === 0) setIsLoadingReadiness(false);
      })
      .catch(() => { setLoadError("Couldn't load companies. Check that the backend is running."); setIsLoadingReadiness(false); });
  }, []);

  useEffect(() => {
    if (selectedCompany == null) return;
    let cancelled = false;
    analyticsService.getReadiness(selectedCompany)
      .then(data => { if (!cancelled) setReadiness(data); })
      .catch(() => { if (!cancelled) { setReadiness(null); setLoadError("Couldn't calculate readiness right now. Please retry."); } })
      .finally(() => { if (!cancelled) setIsLoadingReadiness(false); });
    return () => { cancelled = true; };
  }, [selectedCompany]);

  // Loading flags are set where the selection changes, not in the effect (avoids a cascading render)
  const selectCompany = (id: number) => {
    if (id === selectedCompany) return;
    setIsLoadingReadiness(true);
    setLoadError(null);
    setSelectedCompany(id);
  };

  const companyName = readiness?.company ?? companies.find(c => c.id === selectedCompany)?.name ?? '';

  const skillRadarData = readiness ? [
    ...(readiness.yourStrengths.map(s => ({
      subject: s.topic,
      you: s.yourScore,
      target: s.targetScore,
      fullMark: 10,
    }))),
    ...(readiness.focusAreas.map(f => ({
      subject: f.topic,
      you: f.yourScore,
      target: f.targetScore,
      fullMark: 10,
    }))),
  ] : [];

  return (
    <div ref={containerRef} className="space-y-6 animate-fade-in max-w-5xl mx-auto relative" style={{ willChange: 'transform' }}>

      {/* Header */}
      <Reveal delay={0} className="relative z-10">
        <div className="flex items-center justify-between flex-wrap gap-4">
          <div>
            <RevealText
              as="h1"
              className="text-xl font-semibold tracking-tight text-white"
              text="Readiness Analytics"
              mode="words"
              stagger={40}
            />
            <p className="text-surface-400 mt-1 animate-fade-in" style={{ animationDelay: '300ms', animationFillMode: 'both' }}>Compare your profile against students who cracked target companies</p>
          </div>

          {/* Company Selector */}
          <Reveal delay={200} className="animate-slide-in-right" style={{ animationFillMode: 'both' }}>
            <div className="relative group">
              <Select
                value={selectedCompany == null ? '' : String(selectedCompany)}
                onChange={(v) => selectCompany(parseInt(v))}
                className="px-4 py-2.5 text-sm font-medium min-w-[200px]"
                id="analytics-company-select"
                aria-label="Company"
                options={companies.map(c => ({ value: String(c.id), label: c.name }))}
              />
              <Sparkles className="absolute -top-2 -right-2 w-4 h-4 text-primary-400/50 opacity-0 group-hover:opacity-100 transition-opacity" />
            </div>
          </Reveal>
        </div>
      </Reveal>

      {isLoadingReadiness ? (
        <Reveal delay={100} className="relative z-10">
          <div className="space-y-6">
            <div className="h-40 rounded-lg shimmer" />
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              <div className="h-80 rounded-lg shimmer" style={{ animationDelay: '100ms' }} />
              <div className="h-80 rounded-lg shimmer" style={{ animationDelay: '200ms' }} />
            </div>
          </div>
        </Reveal>
      ) : loadError ? (
        <div role="alert" className="glass flex items-center gap-2 rounded-lg p-5 text-sm text-danger-300">
          <AlertTriangle className="h-4 w-4 shrink-0" /> {loadError}
        </div>
      ) : readiness && (
        <>
          {/* Readiness Summary */}
          <Reveal delay={100} className="relative z-10">
            <div className="glass rounded-lg p-6 border border-white/5 relative overflow-hidden group">
              <h2 className="text-lg font-semibold text-white mb-2 relative z-10 animate-slide-in-right">
                Readiness for: <span className="text-gradient">{companyName}</span>
              </h2>
              <p className="text-sm text-surface-400 mb-6 relative z-10 animate-fade-in" style={{ animationDelay: '100ms', animationFillMode: 'both' }}>
                {readiness.similarStudentsCount > 0
                  ? `Based on the ${readiness.similarStudentsCount === 1 ? 'one student' : `${readiness.similarStudentsCount} students`} who applied here with the profile${readiness.similarStudentsCount === 1 ? '' : 's'} closest to yours`
                  : 'No other students have logged an application here yet, so the rates below are the company average.'}
              </p>

              <div className="grid grid-cols-1 md:grid-cols-3 gap-6 relative z-10">
                {/* Your Cohort Success Rate */}
                <Reveal delay={0} className="text-center animate-scale-in" style={{ animationFillMode: 'both' }}>
                  <div className="relative w-32 h-32 mx-auto mb-3 group">
                    <svg className="w-full h-full -rotate-90" viewBox="0 0 120 120">
                      <circle cx="60" cy="60" r="52" fill="none" stroke="#232326" strokeWidth="12" />
                      <circle cx="60" cy="60" r="52" fill="none" stroke="url(#gaugeGradient)" strokeWidth="12" strokeLinecap="round"
                        strokeDasharray={`${(readiness.similarStudentsSuccessRate / 100) * 327} 327`} />
                      <defs>
                        <linearGradient id="gaugeGradient" x1="0%" y1="0%" x2="100%" y2="0%">
                          <stop offset="0%" stopColor="#7aa2ff" />
                          <stop offset="100%" stopColor="#7aa2ff" />
                        </linearGradient>
                      </defs>
                    </svg>
                    <div className="absolute inset-0 flex flex-col items-center justify-center">
                      <span className="text-3xl font-semibold text-white animate-count-up">{readiness.similarStudentsCount > 0 ? `${readiness.similarStudentsSuccessRate}%` : '—'}</span>
                      <span className="text-xs text-surface-400">{readiness.similarStudentsCount > 0 ? 'Peers selected' : 'No peer data'}</span>
                    </div>
                  </div>
                  <p className="text-sm text-surface-300">
                    vs overall <span className="font-medium text-surface-100">{readiness.overallSuccessRate}%</span>
                    {readiness.similarStudentsSuccessRate > readiness.overallSuccessRate && (
                      <span className="text-success-400 ml-1 flex items-center gap-0.5">— Above average! <TrendingUp className="w-3 h-3" /></span>
                    )}
                  </p>
                </Reveal>

                {/* Benchmark: what the skill comparison is measured against */}
                <Reveal delay={80} className="flex flex-col items-center justify-center text-center animate-slide-up" style={{ animationFillMode: 'both' }}>
                  <Users className="mb-2 h-6 w-6 text-surface-300" />
                  {!readiness.profileComplete ? (
                    <p className="text-sm text-surface-300">
                      Rate your skills on your <Link to="/profile" className="text-primary-400 underline hover:text-primary-300">profile</Link> to see strengths and focus areas.
                    </p>
                  ) : readiness.selectedStudentsCount === 0 ? (
                    <p className="text-sm text-surface-300">No selected students have shared their skills for {companyName} yet, so there's no benchmark to compare against.</p>
                  ) : (
                    <p className="text-sm text-surface-300">
                      Skills compared with <span className="font-medium text-white">{readiness.selectedStudentsCount}</span> {readiness.selectedStudentsCount === 1 ? 'student' : 'students'} selected at {companyName}.
                    </p>
                  )}
                </Reveal>

                {/* Quick Stats */}
                <Reveal delay={160} className="space-y-3 animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                  <div className="flex items-center justify-between p-3 rounded-md bg-white/[0.03] group relative overflow-hidden">
                    <span className="text-xs text-surface-400">Similar Students</span>
                    <span className="text-sm font-semibold text-white transition-transform">{readiness.similarStudentsCount}</span>
                    <div className="absolute inset-0 -translate-x-full group-hover:translate-x-full transition-transform duration-700" />
                  </div>
                  <div className="flex items-center justify-between p-3 rounded-md bg-white/[0.03] group relative overflow-hidden">
                    <span className="text-xs text-surface-400">Strengths</span>
                    <span className="text-sm font-semibold text-success-400 transition-transform">{readiness.yourStrengths.length}</span>
                    <div className="absolute inset-0 -translate-x-full group-hover:translate-x-full transition-transform duration-700" />
                  </div>
                  <div className="flex items-center justify-between p-3 rounded-md bg-white/[0.03] group relative overflow-hidden">
                    <span className="text-xs text-surface-400">Focus Areas</span>
                    <span className="text-sm font-semibold text-warning-400 transition-transform">{readiness.focusAreas.length}</span>
                    <div className="absolute inset-0 -translate-x-full group-hover:translate-x-full transition-transform duration-700" />
                  </div>
                </Reveal>
              </div>
            </div>
          </Reveal>

          {/* Skill Radar + Focus Areas (only when there's a benchmark) */}
          {skillRadarData.length > 0 && <Reveal delay={200}>
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              <Reveal className="relative overflow-hidden group">
                <SkillRadar data={skillRadarData} title="Skill Comparison" />
              </Reveal>

              <div className="space-y-4">
                {/* Strengths */}
                <Reveal delay={0} className="relative overflow-hidden group">
                  <div className="glass rounded-lg p-5 border border-white/5 relative z-10">
                    <h3 className="text-sm font-medium text-surface-100 mb-3 flex items-center gap-2 animate-slide-in-right">
                      <CheckCircle2 className="w-4 h-4 text-success-400" />
                      Your Strengths
                    </h3>
                    <div className="space-y-2">
                      {readiness.yourStrengths.map((strength, i) => (
                        <Reveal key={strength.topic} delay={i * 60} className="flex items-center justify-between p-3 rounded-md border border-surface-800 group relative overflow-hidden animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                          <div>
                            <p className="text-sm font-medium text-surface-100">{strength.topic}</p>
                            <p className="text-xs text-surface-400">Target: {strength.targetScore}/10</p>
                          </div>
                          <div className="text-right">
                            <p className="text-lg font-semibold text-success-400 animate-count-up">{strength.yourScore}/10</p>
                          </div>
                          <div className="absolute inset-0 -translate-x-full group-hover:translate-x-full transition-transform duration-700" />
                        </Reveal>
                      ))}
                    </div>
                  </div>
                </Reveal>

                {/* Focus Areas */}
                <Reveal delay={100} className="relative overflow-hidden group">
                  <div className="glass rounded-lg p-5 border border-white/5 relative z-10">
                    <h3 className="text-sm font-medium text-surface-100 mb-3 flex items-center gap-2 animate-slide-in-right">
                      <Target className="w-4 h-4 text-warning-400" />
                      Recommended Focus Areas
                    </h3>
                    <div className="space-y-3">
                      {readiness.focusAreas.map((area, i) => (
                        <Reveal key={area.topic} delay={i * 80} className="p-3 rounded-md border border-surface-800 group relative overflow-hidden animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                          <div className="flex items-center justify-between mb-2">
                            <p className="text-sm font-medium text-surface-100">{area.topic}</p>
                            <div className="flex items-center gap-2">
                              <span className="text-sm text-warning-400">{area.yourScore}/10</span>
                              <TrendingUp className="w-3 h-3 text-surface-500" />
                              <span className="text-sm text-success-400">{area.targetScore}/10</span>
                            </div>
                          </div>
                          <div className="h-1.5 bg-surface-800 rounded-full overflow-hidden mb-2 group relative">
                            <div className="h-full bg-warning-400 rounded-full animate-grow" style={{ '--target-width': `${Math.min(100, (area.yourScore / area.targetScore) * 100)}%`, width: 0, animationDelay: i * 100 + 300 + 'ms' } as React.CSSProperties} />
                          </div>
                          <p className="text-xs text-surface-400">{area.recommendation}</p>
                          <p className="text-xs text-primary-400 mt-1">{area.prevalence}</p>
                          <div className="absolute inset-0 -translate-x-full group-hover:translate-x-full transition-transform duration-700" />
                        </Reveal>
                      ))}
                    </div>
                  </div>
                </Reveal>
              </div>
            </div>
          </Reveal>}
        </>
      )}
    </div>
  );
}
