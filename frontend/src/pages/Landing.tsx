import { Link } from 'react-router-dom';
import { ArrowRight, Building2, LineChart, ListChecks } from 'lucide-react';
import WarpStarfield from '../components/landing/WarpStarfield';
import TrackMark from '../components/brand/TrackMark';
import { useAuth } from '../hooks/useAuth';

const FEATURES = [
  {
    icon: Building2,
    label: '01 · Companies',
    title: 'Every process, round by round',
    body: 'See how each company actually interviews on your campus: the online test, each technical round, what was asked and who got through.',
  },
  {
    icon: ListChecks,
    label: '02 · Experiences',
    title: 'Written by the people before you',
    body: 'Seniors log their interviews in a few minutes. Their notes stay on campus instead of graduating with them.',
  },
  {
    icon: LineChart,
    label: '03 · Analytics',
    title: 'Know where you stand',
    body: 'Your applications, offers and success rate in one place, with a skill breakdown that shows what to practise next.',
  },
];

const PREVIEW_ROWS = [
  { co: 'Google', role: 'SDE Intern', stage: 'Technical · R3', dot: 'bg-warning-400', when: '2h ago' },
  { co: 'Stripe', role: 'Backend Engineer', stage: 'Offer', dot: 'bg-success-400', when: 'Yesterday' },
  { co: 'Netflix', role: 'SWE I', stage: 'Applied', dot: 'bg-surface-500', when: 'Dec 3' },
  { co: 'Amazon', role: 'SDE I', stage: 'Rejected · OA', dot: 'bg-danger-400', when: 'Nov 28' },
];

const btnPrimary =
  'inline-flex items-center gap-2 rounded-full bg-surface-100 px-4 py-2 text-sm font-medium text-surface-950 transition-colors hover:bg-white';
const btnGhost =
  'inline-flex items-center gap-2 rounded-full border border-white/15 px-4 py-2 text-sm font-medium text-surface-100 transition-colors hover:border-white/30 hover:bg-white/5';

export default function Landing() {
  const { isAuthenticated, isAdmin } = useAuth();
  const appPath = isAdmin ? '/admin' : '/dashboard';
  return (
    <div className="min-h-screen bg-surface-950 text-surface-100">
      <header className="fixed inset-x-0 top-0 z-50 border-b border-white/5 bg-surface-950/70 backdrop-blur-md">
        <nav className="mx-auto flex h-14 max-w-6xl items-center justify-between px-5">
          <Link to="/" className="flex items-center gap-2 text-sm font-semibold tracking-tight">
            <TrackMark className="h-5 w-5 text-primary-400" />
            MyTrackify
          </Link>
          <div className="flex items-center gap-1 text-sm">
            <a href="#features" className="hidden rounded-full px-3 py-1.5 text-surface-300 hover:text-surface-100 sm:block">Features</a>
            <a href="#preview" className="hidden rounded-full px-3 py-1.5 text-surface-300 hover:text-surface-100 sm:block">Product</a>
            {isAuthenticated ? (
              <Link to={appPath} className="ml-1 rounded-full bg-surface-100 px-3 py-1.5 font-medium text-surface-950 hover:bg-white">Open dashboard</Link>
            ) : (
              <>
                <Link to="/login" className="rounded-full px-3 py-1.5 text-surface-300 hover:text-surface-100">Log in</Link>
                <Link to="/register" className="ml-1 rounded-full bg-surface-100 px-3 py-1.5 font-medium text-surface-950 hover:bg-white">Sign up</Link>
              </>
            )}
          </div>
        </nav>
      </header>

      <section className="h-[100svh] min-h-[520px]">
        <WarpStarfield>
          <Link to="/register" className={btnPrimary}>
            Get started <ArrowRight className="h-4 w-4" />
          </Link>
          <Link to="/login" className={btnGhost}>Log in</Link>
        </WarpStarfield>
      </section>

      <section id="features" className="mx-auto max-w-6xl px-5 py-24">
        <p className="label-mono">What it does</p>
        <h2 className="mt-3 max-w-xl text-3xl font-semibold tracking-tight sm:text-4xl">
          Campus placement knowledge, kept in one place.
        </h2>
        <div className="mt-12 grid border-t border-surface-700 sm:grid-cols-3">
          {FEATURES.map((f) => (
            <div key={f.title} className="border-b border-surface-700 py-8 sm:border-b-0 sm:pr-8 sm:[&:not(:first-child)]:border-l sm:[&:not(:first-child)]:pl-8">
              <f.icon className="h-5 w-5 text-surface-300" strokeWidth={1.6} />
              <p className="label-mono mt-6">{f.label}</p>
              <h3 className="mt-2 text-lg font-medium tracking-tight">{f.title}</h3>
              <p className="mt-2 text-sm leading-relaxed text-surface-300">{f.body}</p>
            </div>
          ))}
        </div>
      </section>

      <section id="preview" className="mx-auto max-w-6xl px-5 pb-24">
        <p className="label-mono">The product</p>
        <h2 className="mt-3 text-3xl font-semibold tracking-tight sm:text-4xl">Built like a tool, not a brochure.</h2>
        <div className="mt-10 overflow-hidden rounded-lg border border-surface-700 bg-surface-900">
          <div className="flex items-center justify-between border-b border-surface-700 px-4 py-2.5 text-xs">
            <span className="font-medium">Overview</span>
            <span className="font-mono text-surface-400">Placement season 2026</span>
          </div>
          <div className="grid grid-cols-2 border-b border-surface-700 sm:grid-cols-4">
            {[['Applications', '24'], ['Offers', '3'], ['Success rate', '12.5%'], ['Solved', '412']].map(([k, v], i) => (
              <div key={k} className={`px-4 py-4 ${i ? 'sm:border-l' : ''} ${i % 2 ? 'border-l' : ''} ${i > 1 ? 'border-t sm:border-t-0' : ''} border-surface-700`}>
                <p className="label-mono">{k}</p>
                <p className="mt-1 font-mono text-2xl tabular-nums">{v}</p>
              </div>
            ))}
          </div>
          <div className="overflow-x-auto">
            <table className="w-full min-w-[520px] text-sm">
              <thead>
                <tr className="text-left text-xs text-surface-400">
                  <th className="px-4 py-2.5 font-medium">Company</th>
                  <th className="px-4 py-2.5 font-medium">Role</th>
                  <th className="px-4 py-2.5 font-medium">Stage</th>
                  <th className="px-4 py-2.5 text-right font-medium">Updated</th>
                </tr>
              </thead>
              <tbody>
                {PREVIEW_ROWS.map((r) => (
                  <tr key={r.co} className="border-t border-surface-800">
                    <td className="px-4 py-2.5 font-medium">{r.co}</td>
                    <td className="px-4 py-2.5 text-surface-300">{r.role}</td>
                    <td className="px-4 py-2.5 text-surface-200">
                      <span className={`mr-2 inline-block h-1.5 w-1.5 rounded-full align-middle ${r.dot}`} />
                      {r.stage}
                    </td>
                    <td className="px-4 py-2.5 text-right font-mono text-xs text-surface-400">{r.when}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <section className="border-t border-surface-800">
        <div className="mx-auto flex max-w-6xl flex-col items-start justify-between gap-6 px-5 py-20 sm:flex-row sm:items-center">
          <div>
            <h2 className="text-2xl font-semibold tracking-tight sm:text-3xl">Start before the season does.</h2>
            <p className="mt-2 text-sm text-surface-300">Free for students. Sign in with your college email.</p>
          </div>
          <div className="flex gap-3">
            <Link to="/register" className={btnPrimary}>Create account <ArrowRight className="h-4 w-4" /></Link>
            <Link to="/login" className={btnGhost}>Log in</Link>
          </div>
        </div>
      </section>

      <footer className="border-t border-surface-800">
        <div className="mx-auto flex max-w-6xl flex-col justify-between gap-4 px-5 py-8 text-xs text-surface-400 sm:flex-row">
          <span className="flex items-center gap-2">
            <TrackMark className="h-4 w-4" /> MyTrackify · Placement intelligence
          </span>
          <span className="font-mono">© {new Date().getFullYear()}</span>
        </div>
      </footer>
    </div>
  );
}
