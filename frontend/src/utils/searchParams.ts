import type { SearchParams } from '../types';

/** URL → API params. The URL is the source of truth so links, back/forward and refresh all work. */
export function toSearchParams(url: URLSearchParams): SearchParams {
  const num = (k: string) => (url.get(k) ? Number(url.get(k)) : undefined);
  return {
    q: url.get('q') || undefined,
    topic: url.getAll('topic'),
    roundType: url.get('roundType') || undefined,
    companyId: num('companyId'),
    outcome: url.get('outcome') || undefined,
    difficulty: num('difficulty'),
    page: num('page') ?? 0,
  };
}
