import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { IndianRupee, Lock } from 'lucide-react';
import { companyService } from '../../services/companyService';
import { basedOn } from '../../utils/trust';
import type { CompensationStats } from '../../types';

/**
 * Student-reported offers as ranges. The server only sends figures to contributors, and only once
 * enough students reported one that nobody can be singled out.
 */
export default function CompensationCard({ companyId }: { companyId: number }) {
  const [stats, setStats] = useState<CompensationStats | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    companyService.getCompensation(companyId).then(setStats).catch(() => setFailed(true));
  }, [companyId]);

  if (failed) return null;
  if (!stats) return <div className="h-40 rounded-lg shimmer" />;

  const max = Math.max(1, ...stats.distribution.map(d => d.value));

  return (
    <div className="glass rounded-lg p-6 border border-white/5" id="compensation-card">
      <div className="flex items-center justify-between mb-4">
        <h2 className="text-sm font-semibold text-white flex items-center gap-2">
          <IndianRupee className="w-4 h-4 text-surface-400" /> Reported offers
        </h2>
        {stats.median !== undefined && (
          <span className="text-xs text-surface-400">{basedOn(stats.sampleSize)}</span>
        )}
      </div>

      {!stats.unlocked ? (
        <p className="flex items-start gap-2 text-sm text-surface-300">
          <Lock className="w-4 h-4 mt-0.5 shrink-0 text-surface-400" />
          <span>
            Salary data is for contributors. Log {stats.contributionsRequired - stats.yourContributions} more
            {stats.contributionsRequired - stats.yourContributions === 1 ? ' application' : ' applications'} to see it.{' '}
            <Link to="/log-experience" className="text-primary-400 hover:text-primary-300">Log one now</Link>
          </span>
        </p>
      ) : stats.median === undefined ? (
        <p className="text-sm text-surface-300">
          Not enough reports yet: {stats.sampleSize} of the {stats.minSampleSize} needed before figures are shown,
          so no single offer can be identified.
        </p>
      ) : (
        <>
          <div className="grid grid-cols-2 gap-4">
            <div>
              <p className="text-xs text-surface-400">Median</p>
              <p className="text-xl font-semibold text-white mt-0.5">{stats.median} LPA</p>
            </div>
            <div>
              <p className="text-xs text-surface-400">Middle 50%</p>
              <p className="text-xl font-semibold text-white mt-0.5">{stats.low}–{stats.high} LPA</p>
            </div>
          </div>
          <div className="mt-5 space-y-2" aria-label="Offer distribution">
            {stats.distribution.map(d => (
              <div key={d.name} className="flex items-center gap-3 text-xs">
                <span className="w-20 shrink-0 text-surface-300">{d.name}</span>
                <div className="h-2 flex-1 rounded-full bg-white/[0.05]">
                  <div className="h-2 rounded-full bg-primary-500/70" style={{ width: `${(d.value / max) * 100}%` }} />
                </div>
                <span className="w-10 text-right text-surface-400">{Math.round((d.value / stats.sampleSize) * 100)}%</span>
              </div>
            ))}
          </div>
        </>
      )}
    </div>
  );
}
