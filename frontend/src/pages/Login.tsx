import { useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { Link } from 'react-router-dom';
import { ArrowRight, Eye, EyeOff } from 'lucide-react';
import AuthShell from '../components/layout/AuthShell';

export default function Login() {
  const { login, error, clearError, isLoading } = useAuth();
  const navigate = useNavigate();
  const notice = (useLocation().state as { notice?: string } | null)?.notice;
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [shake, setShake] = useState(false);

  // a quick shake grabs attention when login fails
  useEffect(() => {
    if (!error) return;
    const showId = setTimeout(() => setShake(true), 0);
    const hideId = setTimeout(() => setShake(false), 450);
    return () => {
      clearTimeout(showId);
      clearTimeout(hideId);
    };
  }, [error]);


  const handleSubmit = async (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    e.stopPropagation();
    clearError();
    try {
      const loggedInUser = await login({ email, password });
      if (loggedInUser) {
        navigate(loggedInUser.adminLevel || loggedInUser.role === 'ADMIN' ? '/admin' : '/dashboard');
      }
    } catch (err) {
      console.error('Login failed:', err);
    }
  };

  // Fallback: also handle button click directly in case form submit is bypassed
  const handleButtonClick = async (e: React.MouseEvent<HTMLButtonElement>) => {
    e.preventDefault();
    e.stopPropagation();
    await handleSubmit(e as unknown as React.FormEvent<HTMLFormElement>);
  };

  const field = `input-dark w-full rounded-md px-3 py-2 text-sm ${shake ? 'animate-shake' : ''}`;

  return (
    <AuthShell
      title="Welcome back"
      subtitle="Sign in to your placement dashboard."
      footer={<>New to MyTrackify? <Link to="/register" className="text-surface-100 hover:underline underline-offset-4">Create an account</Link></>}
    >
      {notice && !error && (
        <p role="status" className="mb-5 rounded-md border border-white/10 px-3 py-2 text-sm text-surface-200">{notice}</p>
      )}
      {error && (
        <div role="alert" className="mb-5 flex items-center gap-2 rounded-md border border-danger-400/25 px-3 py-2 text-sm text-danger-400">
          <span className="h-1.5 w-1.5 shrink-0 rounded-full bg-danger-400" />
          {error}
        </div>
      )}

      <form onSubmit={handleSubmit} className="space-y-4">
        <div>
          <label className="label-mono mb-1.5 block" htmlFor="login-email">Email</label>
          <input id="login-email" type="email" value={email} onChange={(e) => setEmail(e.target.value)}
            placeholder="you@college.edu" className={field} autoComplete="email" required />
        </div>

        <div>
          <div className="mb-1.5 flex items-baseline justify-between">
            <label className="label-mono block" htmlFor="login-password">Password</label>
            <Link to="/forgot-password" className="text-xs text-surface-400 hover:text-surface-100">Forgot password?</Link>
          </div>
          <div className="relative">
            <input id="login-password" type={showPassword ? 'text' : 'password'} value={password}
              onChange={(e) => setPassword(e.target.value)} placeholder="••••••••"
              className={`${field} pr-9`} autoComplete="current-password" required minLength={6} />
            <button type="button" onClick={() => setShowPassword(!showPassword)}
              className="absolute right-2 top-1/2 -translate-y-1/2 rounded p-1 text-surface-400 hover:text-surface-100"
              aria-label={showPassword ? 'Hide password' : 'Show password'}>
              {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
            </button>
          </div>
        </div>

        <button type="submit" onClick={handleButtonClick} disabled={isLoading} id="login-submit"
          className="mt-2 flex w-full items-center justify-center gap-2 rounded-full bg-surface-100 px-4 py-2 text-sm font-medium text-surface-950 transition-colors hover:bg-white disabled:cursor-not-allowed disabled:opacity-50">
          {isLoading
            ? <span className="h-4 w-4 animate-spin rounded-full border-2 border-surface-950 border-t-transparent" />
            : <>Sign in <ArrowRight className="h-4 w-4" /></>}
        </button>
      </form>
    </AuthShell>
  );
}
