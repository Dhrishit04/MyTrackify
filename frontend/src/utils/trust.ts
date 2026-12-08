// Small honesty helpers shown next to student-sourced data (spec: "Information Accuracy").

const YEAR_MS = 365 * 24 * 60 * 60 * 1000;

/** "From 2024 · the process may have changed" for anything over a year old, else null. */
export function staleNote(createdAt: string, now: Date = new Date()): string | null {
  const t = new Date(createdAt);
  if (Number.isNaN(t.getTime()) || now.getTime() - t.getTime() < YEAR_MS) return null;
  return `From ${t.getFullYear()} · the process may have changed`;
}

/** "Based on 1 student" / "Based on 7 students". */
export function basedOn(n: number, noun = 'student'): string {
  return `Based on ${n} ${noun}${n === 1 ? '' : 's'}`;
}
