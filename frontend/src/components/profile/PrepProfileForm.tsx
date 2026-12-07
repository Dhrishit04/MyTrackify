import { useState, type FormEvent } from 'react';
import { studentService } from '../../services/studentService';
import type { ApiError, StudentProfile } from '../../types';

const SKILLS = ['DP', 'Graphs', 'Trees', 'Arrays', 'Strings'];

interface Props {
  profile: StudentProfile;
  onSaved: (p: StudentProfile) => void;
  onCancel: () => void;
}

/** Edits the numbers the readiness calculator compares: practice counts, contest rating, self-rated skills. */
export default function PrepProfileForm({ profile, onSaved, onCancel }: Props) {
  const [easy, setEasy] = useState(profile.leetcodeEasy ?? 0);
  const [medium, setMedium] = useState(profile.leetcodeMedium ?? 0);
  const [hard, setHard] = useState(profile.leetcodeHard ?? 0);
  const [rating, setRating] = useState<string>(profile.contestRating != null ? String(profile.contestRating) : '');
  // Shown 0–10, stored 0–1
  const [skills, setSkills] = useState<number[]>(
    SKILLS.map((_, i) => Math.round((profile.skillVector?.[i] ?? 0.5) * 10)));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setError(null);
    try {
      onSaved(await studentService.updateMe({
        leetcodeEasy: easy,
        leetcodeMedium: medium,
        leetcodeHard: hard,
        contestRating: rating === '' ? null : Number(rating),
        skillVector: skills.map(s => s / 10),
      }));
    } catch (err) {
      setError((err as ApiError).response?.data?.message ?? "Couldn't save. Please try again.");
    } finally {
      setSaving(false);
    }
  };

  const num = (label: string, value: number, set: (n: number) => void) => (
    <label className="block">
      <span className="mb-1 block text-xs text-surface-400">{label}</span>
      <input type="number" min={0} max={5000} required value={value}
        onChange={e => set(Math.max(0, Number(e.target.value) || 0))}
        className="input-dark w-full px-3 py-2 text-sm" />
    </label>
  );

  return (
    <form onSubmit={submit} className="space-y-4">
      <div className="grid grid-cols-3 gap-3">
        {num('Easy', easy, setEasy)}
        {num('Medium', medium, setMedium)}
        {num('Hard', hard, setHard)}
      </div>
      <label className="block">
        <span className="mb-1 block text-xs text-surface-400">Contest rating (optional)</span>
        <input type="number" min={0} max={4000} value={rating} onChange={e => setRating(e.target.value)}
          placeholder="e.g. 1600" className="input-dark w-full px-3 py-2 text-sm" />
      </label>
      <fieldset className="space-y-2">
        <legend className="mb-1 text-xs text-surface-400">How confident are you in each topic? (0–10)</legend>
        {SKILLS.map((name, i) => (
          <label key={name} className="flex items-center gap-3 text-sm text-surface-200">
            <span className="w-16 shrink-0">{name}</span>
            <input type="range" min={0} max={10} value={skills[i]} aria-label={`${name} confidence`}
              onChange={e => setSkills(prev => prev.map((v, j) => (j === i ? Number(e.target.value) : v)))}
              className="flex-1 accent-primary-400" />
            <span className="w-6 text-right font-mono text-xs text-surface-300">{skills[i]}</span>
          </label>
        ))}
      </fieldset>
      {error && <p role="alert" className="text-sm text-danger-300">{error}</p>}
      <div className="flex justify-end gap-2">
        <button type="button" onClick={onCancel} className="rounded-full border border-white/10 px-4 py-1.5 text-sm text-surface-200 hover:bg-white/[0.06]">Cancel</button>
        <button type="submit" disabled={saving} className="rounded-full bg-surface-100 px-4 py-1.5 text-sm font-medium text-surface-950 hover:bg-white disabled:opacity-50">
          {saving ? 'Saving…' : 'Save'}
        </button>
      </div>
    </form>
  );
}
