import { useState } from 'react';
import { useAuth } from '../../hooks/useAuth';
import { authService } from '../../services/authService';
import type { ApiError } from '../../types';

/** Until the sign-up link is opened, students can look around but not share experiences. */
export default function VerifyEmailBanner() {
  const { user } = useAuth();
  const [note, setNote] = useState<{ ok: boolean; text: string } | null>(null);
  const [busy, setBusy] = useState(false);

  if (user?.emailVerified !== false) return null;

  const resend = async () => {
    setBusy(true);
    try {
      setNote({ ok: true, text: await authService.resendVerification() });
    } catch (err) {
      setNote({ ok: false, text: (err as ApiError).response?.data?.message ?? "Couldn't send it right now. Try again." });
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="glass flex flex-wrap items-center gap-x-4 gap-y-2 rounded-2xl px-4 py-3 text-sm text-surface-200">
      <p className="flex-1">Confirm your email to share experiences. We sent a link to {user.email}.</p>
      {note && <p role={note.ok ? 'status' : 'alert'} className={note.ok ? 'text-success-400' : 'text-danger-400'}>{note.text}</p>}
      <button type="button" onClick={resend} disabled={busy}
        className="rounded-full border border-white/15 px-3 py-1 text-xs hover:bg-white/10 disabled:opacity-50">
        Send a new link
      </button>
    </div>
  );
}
