import { useEffect, useState } from 'react';
import { Repeat2 } from 'lucide-react';
import { analyticsService } from '../../services/analyticsService';
import type { RejectionAnalysis } from '../../types';

/** Spec Feature 6: where you keep getting stuck, compared with campus and with students like you. */
export default function RejectionPatternsCard() {
  const [data, setData] = useState<RejectionAnalysis | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    analyticsService.getRejectionPatterns().then(setData).catch(() => setFailed(true));
  }, []);

  return (
    <div className="glass rounded-lg p-5 border border-white/5" id="rejection-patterns">
      <h3 className="text-sm font-medium text-surface-100 mb-4 flex items-center gap-2">
        <Repeat2 className="w-4 h-4 text-surface-400" /> Rejection patterns
      </h3>
      {failed && <p className="text-sm text-surface-400">Couldn't load this right now.</p>}
      {!failed && !data && <div className="h-24 rounded-md shimmer" />}
      {data && data.patterns.length === 0 && (
        <p className="text-sm text-surface-400">
          {data.totalRejections === 0
            ? 'No rejected rounds logged. Patterns show up here if you get stuck at the same round more than once.'
            : `No pattern yet: we look for ${data.minRejections}+ rejections at the same round.`}
        </p>
      )}
      <div className="space-y-4">
        {data?.patterns.map(p => (
          <div key={p.roundNumber} className="rounded-md border border-white/5 bg-white/[0.03] p-4">
            <p className="text-sm font-medium text-white">
              {p.rejections} rejections at Round {p.roundNumber} <span className="text-surface-400">({p.roundType})</span>
              <span className="text-surface-500"> · across {p.companies} {p.companies === 1 ? 'company' : 'companies'}</span>
            </p>
            <dl className="mt-3 grid grid-cols-3 gap-3 text-xs">
              <div>
                <dt className="text-surface-400">Campus elimination</dt>
                <dd className="mt-0.5 text-base font-semibold text-surface-100">{p.campusEliminationRate}%</dd>
              </div>
              <div>
                <dt className="text-surface-400" title={`The ${p.cohortSize} students most like you who reached this round`}>Students like you pass</dt>
                <dd className="mt-0.5 text-base font-semibold text-surface-100">{p.cohortPassRate === undefined ? '—' : `${p.cohortPassRate}%`}</dd>
              </div>
              <div>
                <dt className="text-surface-400">You pass</dt>
                <dd className="mt-0.5 text-base font-semibold text-surface-100">{p.yourPassRate}%</dd>
              </div>
            </dl>
            {p.commonTopics.length > 0 && (
              <div className="mt-3 flex flex-wrap gap-1.5">
                {p.commonTopics.map(t => (
                  <span key={t.topic} className="rounded-full bg-danger-500/10 px-2.5 py-0.5 text-xs text-danger-400">
                    {t.topic} · {t.share}%
                  </span>
                ))}
              </div>
            )}
            <p className="mt-3 text-sm text-surface-300">{p.recommendation}</p>
          </div>
        ))}
      </div>
    </div>
  );
}
