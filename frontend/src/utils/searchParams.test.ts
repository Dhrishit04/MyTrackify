import { expect, it } from 'vitest';
import { toSearchParams } from './searchParams';

it('reads repeated topics, numbers and defaults from the URL', () => {
  const p = toSearchParams(new URLSearchParams('q=dp&topic=Graphs&topic=Trees&companyId=3&difficulty=4&page=2'));
  expect(p).toEqual({ q: 'dp', topic: ['Graphs', 'Trees'], roundType: undefined, companyId: 3, outcome: undefined, difficulty: 4, page: 2 });
  expect(toSearchParams(new URLSearchParams(''))).toMatchObject({ q: undefined, topic: [], page: 0 });
});
