import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import AuthShell from '../components/layout/AuthShell';
import { authService } from '../services/authService';
import { useAuth } from '../hooks/useAuth';
import type { ApiError } from '../types';

export default function VerifyEmail() {
  const token = useSearchParams()[0].get('token') ?? '';
  const { isAuthenticated, markEmailVerified } = useAuth();
  const [result, setResult] = useState<{ ok: boolean; message: string } | null>(null);
  const sent = useRef(false); // the token works once; StrictMode runs effects twice in dev

  useEffect(() => {
    if (!token || sent.current) return;
    sent.current = true;
    authService.verifyEmail(token)
      .then(message => { setResult({ ok: true, message }); markEmailVerified(); })
      .catch((err: ApiError) => setResult({
        ok: false,
        message: err.response?.data?.message ?? "Couldn't confirm your email right now. Try the link again.",
      }));
  }, [token, markEmailVerified]);

  const next = isAuthenticated
    ? <Link to="/log-experience" className="text-surface-100 hover:underline underline-offset-4">Share an experience</Link>
    : <Link to="/login" className="text-surface-100 hover:underline underline-offset-4">Sign in</Link>;

  return (
    <AuthShell title="Confirm your email" subtitle="So the experiences here come from real students." footer={next}>
      {!token ? (
        <p role="alert" className="text-sm text-danger-400">This link is missing its token. Send yourself a new one from the app.</p>
      ) : !result ? (
        <p className="text-sm text-surface-300" aria-busy="true">Confirming…</p>
      ) : result.ok ? (
        <p role="status" className="text-sm text-success-400">{result.message}</p>
      ) : (
        <p role="alert" className="text-sm text-danger-400">{result.message}</p>
      )}
    </AuthShell>
  );
}
