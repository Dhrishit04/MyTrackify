import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, PieChart, Pie, Cell } from 'recharts';
import { FileText, Trophy, Target, Building2, PenSquare, Clock, ArrowRight } from 'lucide-react';
import StatCard from '../components/common/StatCard';
import Badge from '../components/common/Badge';
import { analyticsService } from '../services/analyticsService';
import { experienceService } from '../services/experienceService';
import { useAuth } from '../hooks/useAuth';
import type { DashboardStats, ApplicationJourney, ApplicationTypeFilter } from '../types';
import Reveal from '../components/common/Reveal';
import RejectionPatternsCard from '../components/dashboard/RejectionPatternsCard';
import PlacementCard from '../components/dashboard/PlacementCard';

const TYPE_OPTIONS: { value: ApplicationTypeFilter; label: string }[] = [
  { value: 'all', label: 'All' },
  { value: 'On-Campus', label: 'On-campus' },
  { value: 'Off-Campus', label: 'Off-campus' },
];

interface TooltipPayload {
  payload: { name: string; value: number };
  value: number;
}

const OUTCOME_COLORS: Record<string, string> = {
  Selected: '#4cc38a',
  Rejected: '#e5484d',
  'In Progress': '#e5a50a',
  Withdrew: '#55555b',
};
const outcomeColor = (name: string, fallback?: string) => OUTCOME_COLORS[name] ?? fallback;

const CustomTooltip = ({ active, payload, label }: { active?: boolean; payload?: TooltipPayload[]; label?: string }) => {
  if (active && payload && payload.length) {
    return (
      <div className="glass-strong glass-menu rounded-lg p-3 border border-white/10">
        <p className="text-xs text-surface-400 mb-1">{label}</p>
        <p className="text-sm font-semibold text-white">{payload[0].value} applications</p>
      </div>
    );
  }
  return null;
};

export default function Dashboard() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [stats, setStats] = useState<DashboardStats | null>(null);
  const [journeys, setJourneys] = useState<ApplicationJourney[]>([]);
  const [loading, setLoading] = useState(true);
  const [failed, setFailed] = useState(false);
  const [type, setType] = useState<ApplicationTypeFilter>('all');
  const containerRef = useRef<HTMLDivElement>(null);

  const fetchAll = (t: ApplicationTypeFilter) =>
    Promise.all([analyticsService.getDashboardStats(t), experienceService.getMyJourneys()])
      .then(([s, j]) => { setStats(s); setJourneys(j); })
      .catch(() => setFailed(true))
      .finally(() => setLoading(false));
  useEffect(() => { fetchAll('all'); }, []);
  const load = () => { setLoading(true); setFailed(false); fetchAll(type); };
  const selectType = (t: ApplicationTypeFilter) => {
    if (t === type) return;
    setType(t);
    setLoading(true);
    fetchAll(t);
  };
  const shownJourneys = type === 'all' ? journeys : journeys.filter(j => (j.applicationType ?? 'On-Campus') === type);


  const outcomeVariant = (outcome: string) => {
    switch (outcome) {
      case 'Selected': return 'selected';
      case 'Rejected': return 'rejected';
      case 'In Progress': return 'in-progress';
      case 'Withdrew': return 'withdrew';
      default: return 'sector';
    }
  };

  if (failed) {
    return (
      <div role="alert" className="glass flex flex-col items-center gap-3 rounded-lg p-10 text-center">
        <p className="text-surface-200">Couldn't load your dashboard. Make sure the backend is running.</p>
        <button onClick={load} className="rounded-full bg-surface-100 px-4 py-1.5 text-sm font-medium text-surface-950 hover:bg-white">Retry</button>
      </div>
    );
  }

  // Skeleton only on first load; switching the type keeps the page and dims it
  if (!stats) {
    return (
      <div className="space-y-6">
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-4">
          {[...Array(4)].map((_, i) => (
            <Reveal key={i} delay={i * 80}>
              <div className="h-32 rounded-lg shimmer">
                <div className="h-full w-full" />
              </div>
            </Reveal>
          ))}
        </div>
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <Reveal delay={200}>
            <div className="h-80 rounded-lg shimmer">
              <div className="h-full w-full" />
            </div>
          </Reveal>
          <Reveal delay={300}>
            <div className="h-80 rounded-lg shimmer">
              <div className="h-full w-full" />
            </div>
          </Reveal>
        </div>
      </div>
    );
  }

  return (
    <div ref={containerRef} aria-busy={loading} className={`space-y-6 animate-fade-in relative transition-opacity ${loading ? 'opacity-60' : ''}`} style={{ willChange: 'transform' }}>

      {/* Welcome Header */}
      <Reveal delay={0} className="relative z-10">
        <div className="flex items-center justify-between">
          <div>
            <h1 className="text-xl font-semibold tracking-tight text-white animate-slide-up">
              Welcome back, {user?.anonymizedId || 'Student'}
            </h1>
            <p className="text-surface-400 mt-1 animate-fade-in" style={{ animationDelay: '200ms', animationFillMode: 'both' }}>Here's your placement journey at a glance</p>
          </div>
          <div role="radiogroup" aria-label="Which applications" className="ml-auto mr-3 flex rounded-full border border-white/10 p-0.5 text-xs" id="dashboard-type">
            {TYPE_OPTIONS.map(o => (
              <button key={o.value} role="radio" aria-checked={type === o.value} onClick={() => selectType(o.value)}
                className={`rounded-full px-3 py-1 font-medium transition-colors ${type === o.value ? 'bg-surface-100 text-surface-950' : 'text-surface-300 hover:text-surface-100'}`}>
                {o.label}
              </button>
            ))}
          </div>
          <button
            onClick={() => navigate('/log-experience')}
            className="hidden md:inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-surface-100 hover:bg-white text-surface-950 text-sm font-medium transition-colors"
            id="dashboard-log-btn"
          >
            <PenSquare className="w-4 h-4" /> Log experience
          </button>
        </div>
      </Reveal>

      {/* Stat Cards with stagger */}
      <Reveal delay={100}>
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-5 gap-4">
          <Reveal delay={0} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
            <StatCard
              title="Applications"
              value={stats.totalApplications}
              icon={<FileText className="w-5 h-5" />}
              color="primary"
              delay={0}
            />
          </Reveal>
          <Reveal delay={80} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
            <StatCard
              title="Offers"
              value={stats.totalOffers}
              icon={<Trophy className="w-5 h-5" />}
              color="success"
              delay={100}
            />
          </Reveal>
          <Reveal delay={160} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
            <StatCard
              title="Success Rate"
              value={stats.successRate}
              suffix="%"
              icon={<Target className="w-5 h-5" />}
              color="accent"
              delay={200}
            />
          </Reveal>
          <Reveal delay={240} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
            <StatCard
              title="Companies"
              value={stats.companiesExplored}
              icon={<Building2 className="w-5 h-5" />}
              color="warning"
              delay={300}
            />
          </Reveal>
          <Reveal delay={320} className="animate-slide-up" style={{ animationFillMode: 'both' }}>
            <StatCard
              title="Experiences Logged"
              value={stats.experiencesLogged}
              icon={<PenSquare className="w-5 h-5" />}
              color="primary"
              delay={400}
            />
          </Reveal>
        </div>
      </Reveal>

      {/* Charts Row */}
      <Reveal delay={200}>
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          {/* Applications Over Time */}
          <div className="lg:col-span-2 glass rounded-lg p-5 border border-white/5 relative overflow-hidden group">
            <h3 className="text-sm font-medium text-surface-100 mb-4 relative z-10 animate-slide-in-right" style={{ animationDelay: '100ms', animationFillMode: 'both' }}>Applications Over Time</h3>
            <div className="w-full min-h-[260px] relative z-10">
              <ResponsiveContainer width="100%" height={260}>
              <BarChart data={stats.applicationsByMonth}>
                <CartesianGrid strokeDasharray="3 3" stroke="#1f1f22" />
                <XAxis dataKey="name" tick={{ fill: '#7c7c83', fontSize: 11, fontFamily: 'Geist Mono' }} axisLine={{ stroke: '#2e2e33' }} />
                <YAxis allowDecimals={false} tick={{ fill: '#7c7c83', fontSize: 11, fontFamily: 'Geist Mono' }} axisLine={{ stroke: '#2e2e33' }} />
                <Tooltip content={<CustomTooltip />} cursor={{ fill: 'rgba(255,255,255,0.03)' }} />
                <Bar dataKey="value" fill="#7aa2ff" radius={[3, 3, 0, 0]} maxBarSize={40}>
                  {stats.applicationsByMonth.map((_, index) => (
                    <Cell key={`cell-${index}`} fill="#7aa2ff" fillOpacity={0.85} />
                  ))}
                </Bar>
              </BarChart>
            </ResponsiveContainer>
            </div>
          </div>

          {/* Outcome Distribution */}
          <div className="glass rounded-lg p-5 border border-white/5 relative overflow-hidden group">
            <h3 className="text-sm font-medium text-surface-100 mb-4 relative z-10 animate-slide-in-right" style={{ animationDelay: '100ms', animationFillMode: 'both' }}>Outcome Distribution</h3>
            <div className="w-full min-h-[200px] relative z-10">
              <ResponsiveContainer width="100%" height={200}>
              <PieChart>
                <Pie
                  data={stats.outcomeDistribution}
                  cx="50%" cy="50%"
                  innerRadius={55} outerRadius={80}
                  paddingAngle={4}
                  dataKey="value"
                >
                  {stats.outcomeDistribution.map((entry, index) => (
                    <Cell key={`cell-${index}`} fill={outcomeColor(entry.name, entry.color)} strokeWidth={0} />
                  ))}
                </Pie>
                <Tooltip
                  contentStyle={{ background: 'rgba(20,21,28,0.75)', backdropFilter: 'blur(16px)', border: '1px solid rgba(255,255,255,0.1)', borderRadius: '8px', fontSize: 12 }}
                  itemStyle={{ color: '#ededef' }}
                />
              </PieChart>
            </ResponsiveContainer>
            </div>
            {stats.outcomeDistribution.length > 0 && (
            <div className="flex flex-wrap gap-3 justify-center mt-4 relative z-10">
              {stats.outcomeDistribution.map((item, i) => (
                <Reveal key={item.name} delay={i * 80} className="flex items-center gap-1.5 text-xs animate-slide-up" style={{ animationFillMode: 'both' }}>
                  <div className="w-2.5 h-2.5 rounded-full" style={{ background: outcomeColor(item.name, item.color) }} />
                  <span className="text-surface-300">{item.name} ({item.value})</span>
                </Reveal>
              ))}
            </div>
            )}
          </div>
        </div>
      </Reveal>

      {/* Insights Row */}
      <Reveal delay={250}>
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div className="lg:col-span-2"><RejectionPatternsCard /></div>
          <PlacementCard />
        </div>
      </Reveal>

      {/* Bottom Row */}
      <Reveal delay={300}>
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Recent Activity */}
          <div className="glass rounded-lg p-5 border border-white/5 relative overflow-hidden group">
            <div className="flex items-center justify-between mb-4 relative z-10">
              <h3 className="text-sm font-medium text-surface-100 animate-slide-in-right" style={{ animationDelay: '100ms', animationFillMode: 'both' }}>Recent Activity</h3>
              <Clock className="w-4 h-4 text-surface-400" />
            </div>
            <div className="space-y-3 relative z-10">
              {stats.recentActivity.length === 0 && (
                <p className="py-6 text-center text-sm text-surface-400">Nothing yet. Log your first interview to start your timeline.</p>
              )}
              {stats.recentActivity.map((activity, i) => (
                <Reveal key={activity.id} delay={i * 80} className="flex items-center gap-3 p-3 rounded-md hover:bg-white/[0.06] transition-colors animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                  <span className={`h-1.5 w-1.5 shrink-0 rounded-full ${activity.type === 'offer' ? 'bg-success-400' : activity.type === 'experience' ? 'bg-primary-400' : 'bg-surface-500'}`} />
                  <div className="flex-1 min-w-0">
                    <p className="text-sm font-medium text-surface-100 truncate">{activity.title}</p>
                    <p className="text-xs text-surface-400 truncate">{activity.subtitle}</p>
                  </div>
                  <span className="text-xs text-surface-500 whitespace-nowrap">
                    {new Date(activity.timestamp).toLocaleDateString('en-IN', { month: 'short', day: 'numeric' })}
                  </span>
                </Reveal>
              ))}
            </div>
          </div>

          {/* Your Applications */}
          <div className="glass rounded-lg p-5 border border-white/5 relative overflow-hidden group">
            <div className="flex items-center justify-between mb-4 relative z-10">
              <h3 className="text-sm font-medium text-surface-100 animate-slide-in-right" style={{ animationDelay: '100ms', animationFillMode: 'both' }}>Your Applications</h3>
              <button onClick={() => navigate('/profile')} className="text-xs text-primary-400 hover:text-primary-300 flex items-center gap-1 transition-colors group">
                View All <ArrowRight className="w-3 h-3 group-hover:translate-x-1 transition-transform" />
              </button>
            </div>
            <div className="space-y-2 relative z-10">
              {shownJourneys.length === 0 && (
                <p className="py-6 text-center text-sm text-surface-400">No applications logged yet.</p>
              )}
              {shownJourneys.slice(0, 5).map((journey, i) => (
                <Reveal key={journey.id} delay={i * 80} className="flex items-center justify-between p-3 rounded-md hover:bg-white/[0.06] transition-colors animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                  <div className="flex items-center gap-3">
                    <div className="w-8 h-8 rounded-lg bg-surface-700 flex items-center justify-center text-xs font-semibold text-primary-300 transition-transform">
                      {journey.companyName?.charAt(0)}
                    </div>
                    <div>
                      <p className="text-sm font-medium text-surface-100">{journey.companyName}</p>
                      <p className="text-xs text-surface-400">{journey.applicationType} · {journey.applicationDate}</p>
                    </div>
                  </div>
                  <Badge variant={outcomeVariant(journey.finalOutcome) as 'selected' | 'rejected' | 'in-progress' | 'withdrew' | 'sector'}>
                    {journey.finalOutcome}
                  </Badge>
                </Reveal>
              ))}
            </div>
          </div>
        </div>
      </Reveal>
    </div>
  );
}