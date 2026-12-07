import { Navigate } from 'react-router-dom';
import type { ReactNode } from 'react';
import { useAuth } from '../../hooks/useAuth';

/**
 * Keeps the student app and the admin console apart: admins only see /admin,
 * students never see it. Sits inside ProtectedRoute, so the user is logged in.
 * The backend enforces the same split on /api/v1/admin/**; this just stops
 * either side landing on screens that aren't theirs.
 */
export default function AreaRoute({ area, children }: { area: 'student' | 'admin'; children: ReactNode }) {
  const { isAdmin } = useAuth();
  if (area === 'admin' && !isAdmin) return <Navigate to="/dashboard" replace />;
  if (area === 'student' && isAdmin) return <Navigate to="/admin" replace />;
  return <>{children}</>;
}
