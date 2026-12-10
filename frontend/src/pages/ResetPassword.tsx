import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import AuthShell from '../components/layout/AuthShell';
import { authService } from '../services/authService';
import type { ApiError } from '../types';

export default function ResetPassword() {
  const token = useSearchParams()[0].get('token') ?? '';
  const navigate = useNavigate();
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (password !== confirm) {
      setError("The passwords don't match.");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      await authService.resetPassword(token, password);
      navigate('/login', { replace: true, state: { notice: 'Password changed. Sign in with the new one.' } });
    } catch (err) {
      setError((err as ApiError).response?.data?.message ?? "Couldn't change the password right now. Try again.");
      setBusy(false);
    }
  };

  const field = 'input-dark w-full rounded-md px-3 py-2 text-sm';
  return (
    <AuthShell
      title="Choose a new password"
      subtitle="This signs you out everywhere else."
      footer={<Link to="/forgot-password" className="text-surface-100 hover:underline underline-offset-4">Need a new link?</Link>}
    >
      {!token ? (
        <p role="alert" className="text-sm text-danger-400">This link is missing its reset token. Request a new one.</p>
      ) : (
        <form onSubmit={submit} className="space-y-4">
          {error && <p role="alert" className="text-sm text-danger-400">{error}</p>}
          <div>
            <label className="label-mono mb-1.5 block" htmlFor="reset-password">New password</label>
            <input id="reset-password" type="password" value={password} onChange={e => setPassword(e.target.value)}
              required minLength={6} autoComplete="new-password" className={field} />
          </div>
          <div>
            <label className="label-mono mb-1.5 block" htmlFor="reset-confirm">Repeat it</label>
            <input id="reset-confirm" type="password" value={confirm} onChange={e => setConfirm(e.target.value)}
              required minLength={6} autoComplete="new-password" className={field} />
          </div>
          <button type="submit" disabled={busy}
            className="w-full rounded-full bg-surface-100 px-4 py-2 text-sm font-medium text-surface-950 hover:bg-white disabled:opacity-50">
            {busy ? 'Saving…' : 'Change password'}
          </button>
        </form>
      )}
    </AuthShell>
  );
}
