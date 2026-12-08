import { useEffect, useState } from 'react';
import { GraduationCap } from 'lucide-react';
import { analyticsService } from '../../services/analyticsService';
import type { PlacementStats } from '../../types';

/** Campus-drive placement vs the "honest" rate that also counts off-campus offers. */
export default function PlacementCard() {
  const [p, setP] = useState<PlacementStats | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    analyticsService.getPlacement().then(setP).catch(() => setFailed(true));
  }, []);

  return (
    <div className="glass rounded-lg p-5 border border-white/5" id="placement-card">
      <h3 className="text-sm font-medium text-surface-100 mb-4 flex items-center gap-2">
        <GraduationCap className="w-4 h-4 text-surface-400" /> Batch {p?.batch ?? ''} placement
      </h3>
      {failed && <p className="text-sm text-surface-400">Couldn't load this right now.</p>}
      {!failed && !p && <div className="h-24 rounded-md shimmer" />}
      {p && (
        <>
          <div className="space-y-3">
            <Bar label="Placed through campus drives" rate={p.onCampusRate} count={p.placedOnCampus} tone="bg-primary-500/70" />
            <Bar label="Placed through any channel" rate={p.honestRate} count={p.placedOnCampus + p.placedOffCampusOnly} tone="bg-success-500/70" />
          </div>
          <p className="mt-4 text-xs text-surface-400">
            Out of {p.batchStudents} registered {p.batchStudents === 1 ? 'student' : 'students'} in your batch.
            {p.placedOffCampusOnly > 0
              ? ` ${p.placedOffCampusOnly} found their offer off-campus, which campus-only figures miss.`
              : ' Off-campus offers count here too once students log them.'}
          </p>
        </>
      )}
    </div>
  );
}

function Bar({ label, rate, count, tone }: { label: string; rate: number; count: number; tone: string }) {
  return (
    <div>
      <div className="flex justify-between text-xs">
        <span className="text-surface-300">{label}</span>
        <span className="font-medium text-surface-100">{rate}% <span className="text-surface-500">({count})</span></span>
      </div>
      <div className="mt-1.5 h-2 rounded-full bg-white/[0.05]">
        <div className={`h-2 rounded-full ${tone}`} style={{ width: `${Math.min(rate, 100)}%` }} />
      </div>
    </div>
  );
}
