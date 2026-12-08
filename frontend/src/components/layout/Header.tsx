import { ChevronDown, LogOut, User, Settings, Home } from 'lucide-react';
import { useState, useRef, useEffect } from 'react';
import { useAuth } from '../../hooks/useAuth';
import { Link, useNavigate } from 'react-router-dom';
import GlobalSearch from './GlobalSearch';
import NotificationBell from './NotificationBell';

export default function Header() {
  const { user, logout, isAdmin, adminLevel } = useAuth();
  const navigate = useNavigate();
  const [showDropdown, setShowDropdown] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setShowDropdown(false);
      }
    }
    // "/" focuses search unless you're already typing somewhere
    function handleSlash(event: KeyboardEvent) {
      const t = event.target as HTMLElement;
      if (event.key !== '/' || t.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(t.tagName)) return;
      event.preventDefault();
      document.getElementById('global-search')?.focus();
    }
    document.addEventListener('mousedown', handleClickOutside);
    document.addEventListener('keydown', handleSlash);
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
      document.removeEventListener('keydown', handleSlash);
    };
  }, []);

  const handleLogout = () => {
    logout();
    navigate(isAdmin ? '/admin/login' : '/login');
  };

  const name = user?.anonymizedId || 'Student';

  return (
    <header className="glass-strong !rounded-full sticky top-3 z-30 flex h-14 items-center gap-3 py-2 pl-2 pr-2.5 md:top-4">
      {/* Who's here + account menu */}
      <div className="relative" ref={dropdownRef}>
        <button
          onClick={() => setShowDropdown(!showDropdown)}
          className="flex items-center gap-2.5 rounded-full py-1 pl-1 pr-3 hover:bg-white/[0.06]"
          id="user-menu-button"
          aria-expanded={showDropdown}
        >
          <div className="flex h-9 w-9 items-center justify-center rounded-full border border-white/15 bg-white/10 text-sm font-medium text-surface-100">
            {user?.email?.charAt(0).toUpperCase() || 'U'}
          </div>
          <span className="hidden text-sm font-medium text-surface-100 sm:block">Welcome, {name}</span>
          <ChevronDown className={`h-3.5 w-3.5 text-surface-400 transition-transform ${showDropdown ? 'rotate-180' : ''}`} />
        </button>

        {showDropdown && (
          <div className="glass-strong glass-menu absolute left-0 top-full z-50 mt-2 w-56 py-1.5 animate-fade-in">
            <p className="px-3.5 pb-1.5 pt-1 font-mono text-[10px] text-surface-500">
              {user?.branch?.split(' ').map(w => w[0]).join('') || 'CSE'} · {user?.graduationYear || '2025'}
            </p>
            {!isAdmin && <button
              onClick={() => { navigate('/profile'); setShowDropdown(false); }}
              className="flex w-full items-center gap-2.5 px-3.5 py-2 text-[13px] text-surface-200 transition-colors hover:bg-white/[0.06]"
              id="menu-profile"
            >
              <User className="h-4 w-4" strokeWidth={1.75} />
              My Profile
            </button>}
            {!isAdmin && <button
              onClick={() => { navigate('/settings'); setShowDropdown(false); }}
              className="flex w-full items-center gap-2.5 px-3.5 py-2 text-[13px] text-surface-200 transition-colors hover:bg-white/[0.06]"
              id="menu-settings"
            >
              <Settings className="h-4 w-4" strokeWidth={1.75} />
              Settings
            </button>}
            <hr className="my-1 border-white/[0.08]" />
            <button
              onClick={handleLogout}
              className="flex w-full items-center gap-2.5 px-3.5 py-2 text-[13px] text-danger-400 transition-colors hover:bg-white/[0.06]"
              id="menu-logout"
            >
              <LogOut className="h-4 w-4" strokeWidth={1.75} />
              Sign Out
            </button>
          </div>
        )}
      </div>

      {/* Admins get a console label; students get the content search */}
      {isAdmin ? (
        <span className="mx-auto rounded-full border border-warning-400/30 bg-warning-400/10 px-3 py-1 font-mono text-[11px] uppercase tracking-wider text-warning-400">
          Admin console · {adminLevel?.replace('_', ' ') ?? 'Admin'}
        </span>
      ) : (
      <div className="mx-auto hidden w-full max-w-md md:block">
        <GlobalSearch />
      </div>
      )}

      {/* Back to the public landing page */}
      <Link
        to="/"
        className="ml-auto flex h-10 shrink-0 items-center gap-2 rounded-full border border-white/10 px-3 text-sm text-surface-300 transition-colors hover:bg-white/10 hover:text-surface-50 md:ml-0"
        id="home-link"
        aria-label="Home page"
      >
        <Home className="h-4 w-4" />
        <span className="hidden lg:inline">Home</span>
      </Link>

      {/* Notifications are for students; admins send them from the console */}
      {!isAdmin && <NotificationBell />}
    </header>
  );
}
