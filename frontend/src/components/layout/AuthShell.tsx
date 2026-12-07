import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import WarpStarfield from '../landing/WarpStarfield';
import TrackMark from '../brand/TrackMark';

interface AuthShellProps {
  title: string;
  subtitle?: ReactNode;
  children: ReactNode;
  footer?: ReactNode;
  /** Wider card for multi-step forms. */
  wide?: boolean;
}

// Shared frame for Login / Register / Admin login: quiet starfield behind a plain card.
export default function AuthShell({ title, subtitle, children, footer, wide = false }: AuthShellProps) {
  return (
    <div className="relative min-h-dvh overflow-hidden bg-surface-950">
      <div className="pointer-events-none fixed inset-0">
        <WarpStarfield dim interactive={false} autoplay={false} showHud={false} eyebrow={null} title={null} subtitle={null} starCount={1800} cruiseSpeed={0.8} />
      </div>

      <header className="relative z-10 mx-auto flex h-14 max-w-6xl items-center justify-between px-5">
        <Link to="/" className="flex items-center gap-2 text-sm font-semibold tracking-tight text-surface-100">
          <TrackMark className="h-5 w-5 text-primary-400" />
          MyTrackify
        </Link>
        <Link to="/" className="inline-flex items-center gap-1.5 text-sm text-surface-400 hover:text-surface-100">
          <ArrowLeft className="h-4 w-4" /> Home
        </Link>
      </header>

      <main className="relative z-10 flex min-h-[calc(100dvh-3.5rem)] items-center justify-center px-4 py-10">
        <div className={`w-full ${wide ? 'max-w-[520px]' : 'max-w-[380px]'} animate-fade-in`}>
          <div className="rounded-lg border border-surface-700 bg-surface-900/90 p-7 backdrop-blur-sm">
            <h1 className="text-xl font-semibold tracking-tight text-surface-100">{title}</h1>
            {subtitle && <p className="mt-1 text-sm text-surface-400">{subtitle}</p>}
            <div className="mt-6">{children}</div>
          </div>
          {footer && <div className="mt-4 text-center text-sm text-surface-400">{footer}</div>}
        </div>
      </main>
    </div>
  );
}
