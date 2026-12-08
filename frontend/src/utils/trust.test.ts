import { describe, expect, it } from 'vitest';
import { basedOn, staleNote } from './trust';

describe('staleNote', () => {
  const now = new Date('2026-12-07T10:00:00Z');
  it('flags experiences older than a year with their year', () => {
    expect(staleNote('2025-06-01T10:00:00', now)).toBe('From 2025 · the process may have changed');
  });
  it('stays quiet for recent or unparseable dates', () => {
    expect(staleNote('2026-03-01T10:00:00', now)).toBeNull();
    expect(staleNote('not a date', now)).toBeNull();
  });
});

describe('basedOn', () => {
  it('pluralises', () => {
    expect(basedOn(1)).toBe('Based on 1 student');
    expect(basedOn(7, 'application')).toBe('Based on 7 applications');
  });
});
