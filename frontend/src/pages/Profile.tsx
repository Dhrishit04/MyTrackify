import { useEffect, useRef, useState } from 'react';
import { Code2, Trophy, Mail, GraduationCap, BookOpen, Calendar, Edit3 } from 'lucide-react';
import { useAuth } from '../hooks/useAuth';
import SkillRadar from '../components/analytics/SkillRadar';
import Badge from '../components/common/Badge';
import PrepProfileForm from '../components/profile/PrepProfileForm';
import { studentService } from '../services/studentService';
import { experienceService } from '../services/experienceService';
import type { ApplicationJourney, StudentProfile } from '../types';
import Reveal from '../components/common/Reveal';

export default function Profile() {
  const { user } = useAuth();
  const containerRef = useRef<HTMLDivElement>(null);
  const [profile, setProfile] = useState<StudentProfile | null>(null);
  const [journeys, setJourneys] = useState<ApplicationJourney[]>([]);
  const [editing, setEditing] = useState(false);

  useEffect(() => {
    studentService.getMe().then(setProfile).catch(() => {});
    experienceService.getMyJourneys().then(setJourneys).catch(() => {});
  }, []);

  // Session data covers the header until the full profile (stats, skills) arrives
  const p = profile ?? user;
  const skillData = ['DP', 'Graphs', 'Trees', 'Arrays', 'Strings'].map((subject, i) => ({
    subject, you: (p?.skillVector?.[i] ?? 0) * 10, fullMark: 10,
  }));

  const outcomeVariant = (outcome: string) => {
    switch (outcome) {
      case 'Selected': return 'selected';
      case 'Rejected': return 'rejected';
      case 'In Progress': return 'in-progress';
      case 'Withdrew': return 'withdrew';
      default: return 'sector';
    }
  };

  return (
    <div ref={containerRef} className="space-y-6 animate-fade-in max-w-5xl mx-auto relative" style={{ willChange: 'transform' }}>

      {/* Profile Header */}
      <Reveal delay={0} className="relative z-10">
        <div className="glass rounded-lg p-6 border border-white/5 relative overflow-hidden group">
          <div className="absolute top-0 right-0 w-64 h-64 rounded-bl-full" />

          <div className="relative z-10 flex flex-col md:flex-row items-center gap-6">
            {/* Avatar */}
            <div className="relative group">
              <div className="w-20 h-20 rounded-full border border-surface-700 bg-surface-800 flex items-center justify-center text-surface-100 text-2xl font-medium">
                {p?.email?.charAt(0).toUpperCase() || 'U'}
              </div>
            </div>

            <div className="flex-1 text-center md:text-left animate-slide-up" style={{ animationDelay: '100ms', animationFillMode: 'both' }}>
              <h1 className="text-xl font-semibold tracking-tight text-white">{p?.anonymizedId || 'Student'}</h1>
              <div className="flex flex-wrap items-center gap-4 mt-2 justify-center md:justify-start text-sm text-surface-400">
                <span className="flex items-center gap-1.5"><Mail className="w-3.5 h-3.5" />{p?.email}</span>
                <span className="flex items-center gap-1.5"><GraduationCap className="w-3.5 h-3.5" />{p?.graduationYear}</span>
                <span className="flex items-center gap-1.5"><BookOpen className="w-3.5 h-3.5" />{p?.branch}</span>
              </div>
            </div>

            <div className="flex gap-4 animate-fade-in" style={{ animationDelay: '200ms', animationFillMode: 'both' }}>
              <div className="text-center relative">
                <p className="text-2xl font-semibold text-white">{p?.totalApplications || 0}</p>
                <p className="text-xs text-surface-400">Applications</p>
              </div>
              <div className="text-center relative">
                <p className="text-2xl font-semibold text-success-400">{p?.offersReceived || 0}</p>
                <p className="text-xs text-surface-400">Offers</p>
              </div>
              <div className="text-center relative">
                <p className="text-2xl font-semibold text-accent-400">{p?.successRate || 0}%</p>
                <p className="text-xs text-surface-400">Success</p>
              </div>
            </div>
          </div>
        </div>
      </Reveal>

      {/* Skills & LeetCode */}
      <Reveal delay={150}>
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* Skill Radar */}
          <Reveal className="relative overflow-hidden group">
            <SkillRadar data={skillData} title="Skill Profile" />
          </Reveal>

          {/* LeetCode Stats */}
          <Reveal delay={100} className="relative overflow-hidden group">
            <div className="glass rounded-lg p-5 border border-white/5 relative z-10">
              <div className="mb-4 flex items-center justify-between">
                <h3 className="text-sm font-medium text-surface-100 flex items-center gap-2 animate-slide-in-right">
                  <Code2 className="w-5 h-5 text-primary-400" />
                  Coding Profile
                </h3>
                {profile && !editing && (
                  <button onClick={() => setEditing(true)} id="edit-prep-profile"
                    className="flex items-center gap-1.5 rounded-full border border-white/10 px-3 py-1 text-xs text-surface-200 hover:bg-white/[0.06]">
                    <Edit3 className="h-3.5 w-3.5" /> Edit
                  </button>
                )}
              </div>
              {editing && profile ? (
                <PrepProfileForm profile={profile} onCancel={() => setEditing(false)}
                  onSaved={(updated) => { setProfile(updated); setEditing(false); }} />
              ) : (
              <div className="space-y-4">
                <Reveal delay={0} className="flex items-center justify-between p-3 rounded-md bg-white/[0.03] animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                  <span className="text-sm text-surface-300">Total Problems</span>
                  <span className="text-lg font-semibold text-white animate-count-up">{p?.leetcodeCount || 0}</span>
                </Reveal>
                <Reveal delay={80} className="grid grid-cols-3 gap-3">
                  <div className="p-3 rounded-md bg-success-500/10 border border-success-500/20 text-center animate-scale-in" style={{ animationFillMode: 'both' }}>
                    <p className="text-lg font-semibold text-success-400">{p?.leetcodeEasy || 0}</p>
                    <p className="text-xs text-surface-400">Easy</p>
                  </div>
                  <div className="p-3 rounded-md bg-warning-500/10 border border-warning-500/20 text-center animate-scale-in" style={{ animationDelay: '50ms', animationFillMode: 'both' }}>
                    <p className="text-lg font-semibold text-warning-400">{p?.leetcodeMedium || 0}</p>
                    <p className="text-xs text-surface-400">Medium</p>
                  </div>
                  <div className="p-3 rounded-md bg-danger-500/10 border border-danger-500/20 text-center animate-scale-in" style={{ animationDelay: '100ms', animationFillMode: 'both' }}>
                    <p className="text-lg font-semibold text-danger-400">{p?.leetcodeHard || 0}</p>
                    <p className="text-xs text-surface-400">Hard</p>
                  </div>
                </Reveal>
                {p?.contestRating != null && (
                  <Reveal delay={160} className="flex items-center justify-between p-3 rounded-md bg-white/[0.03] animate-slide-in-right" style={{ animationFillMode: 'both' }}>
                    <span className="text-sm text-surface-300 flex items-center gap-1.5">
                      <Trophy className="w-4 h-4 text-warning-400" />
                      Contest Rating
                    </span>
                    <span className="text-lg font-semibold text-gradient animate-count-up">{p.contestRating}</span>
                  </Reveal>
                )}
                <Reveal delay={240} className="animate-fade-in" style={{ animationFillMode: 'both' }}>
                  <p className="text-xs text-surface-400 mb-1.5">CGPA Range</p>
                  <p className="text-sm font-medium text-surface-100">{p?.cgpaRange || 'Not set'}</p>
                </Reveal>
              </div>
              )}
            </div>
          </Reveal>
        </div>
      </Reveal>

      {/* Application History */}
      <Reveal delay={300}>
        <div className="glass rounded-lg p-5 border border-white/5 relative overflow-hidden group">
          <div className="flex items-center justify-between mb-4 relative z-10">
            <h3 className="text-sm font-medium text-surface-100 flex items-center gap-2 animate-slide-in-right">
              <Calendar className="w-5 h-5 text-primary-400" />
              Application History
            </h3>
          </div>
          <div className="overflow-x-auto relative z-10">
            <table className="w-full">
              <thead>
                <tr className="border-b border-white/5">
                  <th className="text-left text-xs font-medium text-surface-400 pb-3 pr-4">Company</th>
                  <th className="text-left text-xs font-medium text-surface-400 pb-3 pr-4">Type</th>
                  <th className="text-left text-xs font-medium text-surface-400 pb-3 pr-4">Date</th>
                  <th className="text-left text-xs font-medium text-surface-400 pb-3 pr-4">Round Reached</th>
                  <th className="text-left text-xs font-medium text-surface-400 pb-3 pr-4">CTC</th>
                  <th className="text-left text-xs font-medium text-surface-400 pb-3">Outcome</th>
                </tr>
              </thead>
              <tbody>
                {journeys.length === 0 && (
                  <tr><td colSpan={6} className="py-8 text-center text-sm text-surface-400">No applications logged yet.</td></tr>
                )}
                {journeys.map((j, i) => (
                  <Reveal as="tr" key={j.id} delay={i * 50} className="border-b border-white/[0.03] hover:bg-white/[0.06] transition-colors group">
                      <td className="py-3 pr-4">
                        <div className="flex items-center gap-2">
                          <div className="w-7 h-7 rounded-md bg-surface-700 flex items-center justify-center text-xs font-semibold text-primary-300 transition-transform">
                            {j.companyName?.charAt(0)}
                          </div>
                          <span className="text-sm font-medium text-surface-100">{j.companyName}</span>
                        </div>
                      </td>
                      <td className="py-3 pr-4 text-xs text-surface-300">{j.applicationType}</td>
                      <td className="py-3 pr-4 text-xs text-surface-300">{j.applicationDate}</td>
                      <td className="py-3 pr-4 text-xs text-surface-300">{j.finalRoundReached || '—'}</td>
                      <td className="py-3 pr-4 text-sm font-medium text-surface-100">
                        {j.compensationOffered ? `${j.compensationOffered} LPA` : '—'}
                      </td>
                      <td className="py-3">
                        <Badge variant={outcomeVariant(j.finalOutcome) as 'selected' | 'rejected' | 'in-progress' | 'withdrew' | 'sector'}>{j.finalOutcome}</Badge>
                      </td>
                    </Reveal>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </Reveal>
    </div>
  );
}
