import { Shield } from 'lucide-react';
import Login from './Login';

/**
 * Admin login page — wraps the regular login form with an admin badge.
 * Route: /admin/login
 */
export default function AdminLogin() {
  return (
    <div className="relative">
      {/* Admin badge overlay */}
      <div className="absolute top-3.5 left-1/2 -translate-x-1/2 z-20">
        <div className="flex items-center gap-1.5 rounded-full border border-warning-400/30 px-3 py-1 font-mono text-[11px] uppercase tracking-wider text-warning-400">
          <Shield className="h-3.5 w-3.5" />
          Admin Portal
        </div>
      </div>
      <Login />
    </div>
  );
}