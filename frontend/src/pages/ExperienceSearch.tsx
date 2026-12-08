import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { MessagesSquare, Search, X, ChevronLeft, ChevronRight } from 'lucide-react';
import ExperienceCard from '../components/company/ExperienceCard';
import { experienceService } from '../services/experienceService';
import { toSearchParams } from '../utils/searchParams';
import type { FacetName, SearchParams, SearchResult } from '../types';

const FACETS: { name: FacetName; title: string; param: keyof SearchParams; multi?: boolean; limit?: number }[] = [
  { name: 'topic', title: 'Topic', param: 'topic', multi: true, limit: 14 },
  { name: 'roundType', title: 'Round', param: 'roundType' },
  { name: 'company', title: 'Company', param: 'companyId', limit: 10 },
  { name: 'difficulty', title: 'Difficulty', param: 'difficulty' },
  { name: 'outcome', title: 'Outcome', param: 'outcome' },
];

export default function ExperienceSearch() {
  const [url, setUrl] = useSearchParams();
  const key = url.toString();
  const urlQ = url.get('q') ?? '';
  const [text, setText] = useState(urlQ);
  const [state, setState] = useState<{ key: string; result?: SearchResult; error?: boolean }>({ key: '\0' });
  const loading = state.key !== key;
  const result = state.result;

  // The header search can change ?q= while this page is open: follow it
  const [prevUrlQ, setPrevUrlQ] = useState(urlQ);
  if (prevUrlQ !== urlQ) {
    setPrevUrlQ(urlQ);
    setText(urlQ);
  }

  useEffect(() => {
    let cancelled = false;
    experienceService.search(toSearchParams(new URLSearchParams(key)))
      .then(r => { if (!cancelled) setState({ key, result: r }); })
      .catch(() => { if (!cancelled) setState({ key, error: true }); });
    return () => { cancelled = true; };
  }, [key]);

  // Typing updates ?q= after a short pause, replacing history so Back skips the keystrokes
  useEffect(() => {
    if (text.trim() === urlQ) return;
    const t = setTimeout(() => {
      const next = new URLSearchParams(url);
      if (text.trim()) next.set('q', text.trim()); else next.delete('q');
      next.delete('page');
      setUrl(next, { replace: true });
    }, 300);
    return () => clearTimeout(t);
  }, [text, urlQ, url, setUrl]);

  const isSelected = (param: string, value: string) => url.getAll(param).includes(value);

  const toggle = (param: string, value: string, multi?: boolean) => {
    const next = new URLSearchParams(url);
    if (multi) {
      const values = next.getAll(param);
      next.delete(param);
      (values.includes(value) ? values.filter(v => v !== value) : [...values, value]).forEach(v => next.append(param, v));
    } else if (next.get(param) === value) {
      next.delete(param);
    } else {
      next.set(param, value);
    }
    next.delete('page');
    setUrl(next);
  };

  const setPage = (p: number) => {
    const next = new URLSearchParams(url);
    if (p > 0) next.set('page', String(p)); else next.delete('page');
    setUrl(next);
    window.scrollTo({ top: 0 });
  };

  const activeFilters = FACETS.flatMap(f => url.getAll(f.param).map(v => ({ f, v })));
  const page = result?.page ?? 0;
  const pages = result ? Math.max(1, Math.ceil(result.total / result.pageSize)) : 1;
  const labelOf = (name: FacetName, value: string) =>
    result?.facets[name]?.find(x => x.value === value)?.label ?? value;

  return (
    <div className="space-y-6 animate-fade-in">
      <div>
        <h1 className="text-xl font-semibold tracking-tight text-white flex items-center gap-2">
          <MessagesSquare className="w-5 h-5 text-surface-400" /> Search experiences
        </h1>
        <p className="text-surface-400 mt-1">Every interview students logged, searchable by question, topic, round and company</p>
      </div>

      <div className="relative">
        <Search className="absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-surface-400" />
        <input
          type="search"
          value={text}
          onChange={e => setText(e.target.value)}
          placeholder='Try "dijkstra", "system design" or "sql joins"'
          aria-label="Search interview experiences"
          className="input-dark w-full rounded-full py-3 pl-11 pr-4 text-sm"
          id="experience-search"
        />
      </div>

      {activeFilters.length > 0 && (
        <div className="flex flex-wrap items-center gap-2">
          {activeFilters.map(({ f, v }) => (
            <button key={`${f.param}=${v}`} onClick={() => toggle(f.param, v, f.multi)}
              className="inline-flex items-center gap-1.5 rounded-full bg-primary-600/20 px-3 py-1 text-xs text-primary-300 hover:bg-primary-600/30">
              {f.title}: {labelOf(f.name, v)} <X className="h-3 w-3" />
            </button>
          ))}
          <button onClick={() => setUrl(urlQ ? { q: urlQ } : {})} className="text-xs text-surface-400 hover:text-surface-200">Clear filters</button>
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-[240px_1fr]">
        {/* Facets */}
        <aside className="space-y-5" aria-label="Filters">
          {FACETS.map(f => {
            const values = (result?.facets[f.name] ?? []).slice(0, f.limit ?? 20);
            if (values.length === 0) return null;
            return (
              <div key={f.name}>
                <p className="label-mono mb-2">{f.title}</p>
                <div className="flex flex-wrap gap-1.5">
                  {values.map(v => {
                    const on = isSelected(f.param, v.value);
                    return (
                      <button key={v.value} onClick={() => toggle(f.param, v.value, f.multi)} aria-pressed={on}
                        className={`rounded-full border px-2.5 py-1 text-xs transition-colors ${
                          on ? 'border-primary-500/30 bg-primary-600/25 text-primary-300'
                             : 'border-white/5 bg-white/[0.05] text-surface-300 hover:border-white/10 hover:text-surface-100'}`}>
                        {v.label} <span className="text-surface-500">{v.count}</span>
                      </button>
                    );
                  })}
                </div>
              </div>
            );
          })}
        </aside>

        {/* Results */}
        <section aria-live="polite" aria-busy={loading} className={`space-y-4 transition-opacity ${loading && result ? 'opacity-60' : ''}`}>
          {state.error && !loading && (
            <p role="alert" className="glass rounded-lg p-6 text-center text-surface-300">Search isn't available right now. Try again in a moment.</p>
          )}
          {!result && loading && [...Array(3)].map((_, i) => <div key={i} className="h-40 rounded-md shimmer" />)}
          {result && (
            <>
              <p className="text-xs text-surface-400" id="search-summary">
                {result.total} {result.total === 1 ? 'experience' : 'experiences'}
                {result.engine === 'elasticsearch' ? ' · ranked by Elasticsearch' : ''}
              </p>
              {result.items.length === 0 && (
                <p className="glass rounded-lg p-8 text-center text-surface-400">
                  Nothing matches. Try fewer words or remove a filter.
                </p>
              )}
              {result.items.map((exp, i) => <ExperienceCard key={exp.id} experience={exp} index={i} showCompany />)}
              {pages > 1 && (
                <div className="flex items-center justify-center gap-3 pt-2 text-sm">
                  <button disabled={page === 0} onClick={() => setPage(page - 1)}
                    className="inline-flex items-center gap-1 rounded-full border border-white/10 px-3 py-1.5 text-surface-200 disabled:opacity-40">
                    <ChevronLeft className="h-4 w-4" /> Previous
                  </button>
                  <span className="text-surface-400">Page {page + 1} of {pages}</span>
                  <button disabled={page + 1 >= pages} onClick={() => setPage(page + 1)}
                    className="inline-flex items-center gap-1 rounded-full border border-white/10 px-3 py-1.5 text-surface-200 disabled:opacity-40">
                    Next <ChevronRight className="h-4 w-4" />
                  </button>
                </div>
              )}
            </>
          )}
        </section>
      </div>
    </div>
  );
}
