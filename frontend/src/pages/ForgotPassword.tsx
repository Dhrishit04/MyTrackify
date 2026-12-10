import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import AuthShell from '../components/layout/AuthShell';
import { authService } from '../services/authService';
import type { ApiError } from '../types';

export default function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [sent, setSent] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      setSent(await authService.forgotPassword(email));
    } catch (err) {
      setError((err as ApiError).response?.data?.message ?? "Couldn't send the link right now. Try again.");
    } finally {
      setBusy(false);
    }
  };

  return (
    <AuthShell
      title="Reset your password"
      subtitle="We'll email you a link to choose a new one."
      footer={<Link to="/login" className="text-surface-100 hover:underline underline-offset-4">Back to sign in</Link>}
    >
      {sent ? (
        <p role="status" className="text-sm text-surface-200">{sent} It works once, for 30 minutes.</p>
      ) : (
        <form onSubmit={submit} className="space-y-4">
          {error && <p role="alert" className="text-sm text-danger-400">{error}</p>}
          <div>
            <label className="label-mono mb-1.5 block" htmlFor="forgot-email">Email</label>
            <input id="forgot-email" type="email" value={email} onChange={e => setEmail(e.target.value)} required
              placeholder="you@college.edu" autoComplete="email" className="input-dark w-full rounded-md px-3 py-2 text-sm" />
          </div>
          <button type="submit" disabled={busy}
            className="w-full rounded-full bg-surface-100 px-4 py-2 text-sm font-medium text-surface-950 hover:bg-white disabled:opacity-50">
            {busy ? 'Sending…' : 'Email me a reset link'}
          </button>
        </form>
      )}
    </AuthShell>
  );
}
