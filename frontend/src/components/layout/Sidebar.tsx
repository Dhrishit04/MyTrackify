import { Link, useLocation } from 'react-router-dom';
import { LayoutDashboard, Building2, PenSquare, UserCircle, BarChart3, MessagesSquare } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import TrackMark from '../brand/TrackMark';
import { visibleAdminTabs } from '../admin/adminTabs';

const studentItems = [
  { to: '/dashboard', icon: LayoutDashboard, label: 'Overview' },
  { to: '/companies', icon: Building2, label: 'Companies' },
  { to: '/experiences', icon: MessagesSquare, label: 'Search experiences' },
  { to: '/analytics', icon: BarChart3, label: 'Analytics' },
  { to: '/log-experience', icon: PenSquare, label: 'Log experience' },
  { to: '/profile', icon: UserCircle, label: 'Profile' },
];

const itemClass = (active: boolean) =>
  `group relative flex h-10 w-10 items-center justify-center rounded-full transition-colors ${
    active
      ? 'bg-surface-100 text-surface-950 shadow-[0_4px_14px_-4px_rgba(255,255,255,0.35)]'
      : 'text-surface-300 hover:bg-white/10 hover:text-surface-100'
  }`;

// Floating glass rail: vertical pill on the left from md up, bottom tab pill on phones.
// Students get the app; admins get only the console sections their level allows.
export default function Sidebar() {
  const { isAdmin, adminLevel, hasPermission } = useAuth();
  const { pathname, search } = useLocation();

  const items = isAdmin
    ? (() => {
        const tabs = visibleAdminTabs(adminLevel, hasPermission);
        const current = new URLSearchParams(search).get('tab') ?? tabs[0]?.id;
        return tabs.map(t => ({ to: `/admin?tab=${t.id}`, icon: t.icon, label: t.label, active: t.id === current }));
      })()
    : studentItems.map(i => ({ ...i, active: pathname === i.to || pathname.startsWith(i.to + '/') }));

  return (
    <nav
      aria-label={isAdmin ? 'Admin console' : 'Main'}
      className="glass-strong !rounded-full fixed bottom-3 left-1/2 z-40 flex -translate-x-1/2 items-center gap-1 p-1.5 md:bottom-auto md:left-4 md:top-1/2 md:-translate-y-1/2 md:translate-x-0 md:flex-col"
    >
      <div className="hidden h-10 w-10 items-center justify-center md:flex">
        <TrackMark className={`h-5 w-5 ${isAdmin ? 'text-warning-400' : 'text-primary-400'}`} />
      </div>
      {items.map((item) => (
        // Plain Link with computed active: admin items share /admin and differ by ?tab=, which NavLink ignores
        <Link
          key={item.to}
          to={item.to}
          aria-label={item.label}
          id={`nav-${item.label.toLowerCase().replace(/ /g, '-')}`}
          className={itemClass(item.active)}
          aria-current={item.active ? 'page' : undefined}
        >
          <item.icon className="h-[18px] w-[18px]" strokeWidth={1.9} />
          <span className="glass-strong glass-menu pointer-events-none absolute left-full ml-3 hidden whitespace-nowrap !rounded-lg px-2.5 py-1 text-xs text-surface-100 opacity-0 transition-opacity group-hover:opacity-100 md:block">
            {item.label}
          </span>
        </Link>
      ))}
    </nav>
  );
}
