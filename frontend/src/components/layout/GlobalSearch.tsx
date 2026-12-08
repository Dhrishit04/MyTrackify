import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { ArrowRight, Building2, MessagesSquare, Search } from 'lucide-react';
import { companyService, matchesCompany } from '../../services/companyService';
import type { Company } from '../../types';

/**
 * Header search: live company matches (name, sector, role), then two jump rows:
 * the filtered company library and a full-text search of interview experiences.
 */
export default function GlobalSearch() {
  const navigate = useNavigate();
  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(0);
  const [companies, setCompanies] = useState<Company[] | null>(null);
  const boxRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  const q = query.trim();
  const results = q && companies ? companies.filter(c => matchesCompany(c, q)).slice(0, 6) : [];
  // The last two rows are always "See all companies" and "Search experiences"
  const rowCount = q ? results.length + 2 : 0;

  useEffect(() => {
    const outside = (e: MouseEvent) => {
      if (!boxRef.current?.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', outside);
    return () => document.removeEventListener('mousedown', outside);
  }, []);

  // Load the company list the first time the box is used, not on every page
  const loadOnce = () => {
    if (companies === null) companyService.getCompanies().then(setCompanies).catch(() => setCompanies([]));
  };

  const go = (path: string) => {
    setOpen(false);
    setQuery('');
    inputRef.current?.blur();
    navigate(path);
  };
  const seeAll = () => go(`/companies?search=${encodeURIComponent(q)}`);
  const searchExperiences = () => go(`/experiences?q=${encodeURIComponent(q)}`);
  const choose = (i: number) => {
    if (i < results.length) go(`/companies/${results[i].id}`);
    else if (i === results.length) seeAll();
    else searchExperiences();
  };

  const onKeyDown = (e: KeyboardEvent<HTMLInputElement>) => {
    if (e.key === 'Escape') { setOpen(false); inputRef.current?.blur(); return; }
    if (!q) return;
    if (e.key === 'ArrowDown') { e.preventDefault(); setOpen(true); setActive(i => Math.min(i + 1, rowCount - 1)); }
    else if (e.key === 'ArrowUp') { e.preventDefault(); setActive(i => Math.max(i - 1, 0)); }
    else if (e.key === 'Enter') { e.preventDefault(); choose(active); }
  };

  const roleHit = (c: Company) => c.typicalRoles.find(r => r.toLowerCase().includes(q.toLowerCase()));

  return (
    <div ref={boxRef} className="relative">
      <Search className="absolute left-3.5 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-surface-400" />
      <input
        ref={inputRef}
        type="text"
        role="combobox"
        aria-expanded={open && !!q}
        aria-controls="global-search-results"
        aria-autocomplete="list"
        placeholder="Search companies, roles, interview questions…"
        value={query}
        onFocus={() => { loadOnce(); setOpen(true); }}
        onChange={e => { setQuery(e.target.value); setActive(0); setOpen(true); }}
        onKeyDown={onKeyDown}
        className="w-full rounded-full border border-white/10 bg-white/[0.06] py-2 pl-9 pr-10 text-[13px] text-surface-100 placeholder:text-surface-500 transition-colors focus:border-primary-400/60 focus:bg-white/[0.09] focus:outline-none"
        id="global-search"
      />
      <kbd className="absolute right-3 top-1/2 -translate-y-1/2">/</kbd>

      {open && q && (
        <ul id="global-search-results" role="listbox"
          className="glass-strong glass-menu absolute left-0 right-0 top-full z-50 mt-2 !rounded-2xl p-1.5 text-sm animate-fade-in">
          {companies === null && <li className="px-3 py-2 text-surface-400">Searching…</li>}
          {companies !== null && results.length === 0 && (
            <li className="px-3 py-2 text-surface-400">No companies match “{q}”</li>
          )}
          {results.map((c, i) => (
            <li key={c.id} role="option" aria-selected={i === active}
              onMouseEnter={() => setActive(i)} onMouseDown={e => e.preventDefault()} onClick={() => choose(i)}
              className={`flex cursor-pointer items-center gap-3 rounded-full px-3 py-2 ${i === active ? 'bg-white/10 text-surface-50' : 'text-surface-200'}`}>
              <Building2 className="h-4 w-4 shrink-0 text-surface-400" />
              <span className="flex-1 truncate">{c.name}</span>
              <span className="truncate text-xs text-surface-400">{roleHit(c) ?? c.sector}</span>
            </li>
          ))}
          <li role="option" aria-selected={active === results.length}
            onMouseEnter={() => setActive(results.length)} onMouseDown={e => e.preventDefault()} onClick={seeAll}
            className={`mt-1 flex cursor-pointer items-center gap-2 rounded-full border-t border-white/[0.06] px-3 py-2 text-xs ${active === results.length ? 'bg-white/10 text-surface-50' : 'text-surface-300'}`}>
            See all companies matching “{q}” <ArrowRight className="ml-auto h-3.5 w-3.5" />
          </li>
          <li role="option" aria-selected={active === results.length + 1} id="global-search-experiences"
            onMouseEnter={() => setActive(results.length + 1)} onMouseDown={e => e.preventDefault()} onClick={searchExperiences}
            className={`flex cursor-pointer items-center gap-2 rounded-full px-3 py-2 text-xs ${active === results.length + 1 ? 'bg-white/10 text-surface-50' : 'text-surface-300'}`}>
            <MessagesSquare className="h-3.5 w-3.5" /> Search interview experiences for “{q}” <ArrowRight className="ml-auto h-3.5 w-3.5" />
          </li>
        </ul>
      )}
    </div>
  );
}
