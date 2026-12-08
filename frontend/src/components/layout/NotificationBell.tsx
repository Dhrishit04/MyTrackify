import { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Bell } from 'lucide-react';
import { studentService } from '../../services/studentService';
import { subscribeToNotifications } from '../../services/notificationStream';
import type { NotificationFeed } from '../../types';

const timeAgo = (iso: string) => {
  const mins = Math.round((Date.now() - new Date(iso).getTime()) / 60_000);
  if (mins < 1) return 'just now';
  if (mins < 60) return `${mins}m ago`;
  if (mins < 60 * 24) return `${Math.round(mins / 60)}h ago`;
  return new Date(iso).toLocaleDateString('en-IN', { day: 'numeric', month: 'short' });
};

export default function NotificationBell() {
  const navigate = useNavigate();
  const [feed, setFeed] = useState<NotificationFeed | null>(null);
  const [open, setOpen] = useState(false);
  const boxRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const load = () => studentService.getNotifications().then(setFeed).catch(() => {});
    load();
    // The server pushes "something new" over SSE; re-read the feed when it does
    const stop = subscribeToNotifications(load);
    const outside = (e: MouseEvent) => {
      if (!boxRef.current?.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', outside);
    return () => { stop(); document.removeEventListener('mousedown', outside); };
  }, []);

  const toggle = () => {
    const opening = !open;
    setOpen(opening);
    // Opening marks everything read on the server; rows keep their "new" highlight until the next fetch
    if (opening && feed && feed.unreadCount > 0) {
      setFeed({ ...feed, unreadCount: 0 });
      studentService.markNotificationsRead().catch(() => {});
    }
  };

  const unread = feed?.unreadCount ?? 0;

  return (
    <div ref={boxRef} className="relative">
      <button
        onClick={toggle}
        className="relative flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-surface-100 text-surface-950 transition-colors hover:bg-white"
        id="notification-bell"
        aria-label={unread ? `Notifications, ${unread} unread` : 'Notifications'}
        aria-expanded={open}
      >
        <Bell className="h-4 w-4" strokeWidth={2} />
        {unread > 0 && (
          <span className="absolute -right-0.5 -top-0.5 flex h-4 min-w-4 items-center justify-center rounded-full bg-danger-500 px-1 text-[10px] font-semibold text-white">
            {unread > 9 ? '9+' : unread}
          </span>
        )}
      </button>

      {open && (
        <div className="glass-strong glass-menu absolute right-0 top-full z-50 mt-2 w-80 !rounded-2xl p-1.5 animate-fade-in" role="dialog" aria-label="Notifications">
          <p className="px-3 pb-1 pt-1.5 text-xs font-medium text-surface-300">Notifications</p>
          {!feed || feed.items.length === 0 ? (
            <p className="px-3 py-6 text-center text-sm text-surface-400">You're all caught up.</p>
          ) : (
            <ul className="max-h-80 overflow-y-auto">
              {feed.items.map(n => (
                <li key={n.id}>
                  <button
                    onClick={() => { if (n.link) { setOpen(false); navigate(n.link); } }}
                    className={`flex w-full gap-2.5 rounded-xl px-3 py-2.5 text-left ${n.link ? 'hover:bg-white/[0.06]' : 'cursor-default'}`}
                  >
                    <span className={`mt-1.5 h-1.5 w-1.5 shrink-0 rounded-full ${n.unread ? 'bg-primary-400' : 'bg-transparent'}`} />
                    <span className="min-w-0 flex-1">
                      <span className="block whitespace-pre-line break-words text-[13px] text-surface-100">{n.message}</span>
                      <span className="mt-0.5 block text-[11px] text-surface-500">{timeAgo(n.createdAt)}</span>
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}
