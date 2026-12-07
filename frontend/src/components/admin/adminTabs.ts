import { Activity, Users, Building2, FileText, UserCog, ClipboardList, Bell } from 'lucide-react';
import type { AdminLevel } from '../../types';

export type AdminTab = 'overview' | 'students' | 'companies' | 'experiences' | 'users' | 'audit' | 'notifications';

interface AdminTabDef {
  id: AdminTab;
  label: string;
  icon: typeof Activity;
  /** Minimum admin level required to see this tab. */
  minLevel: AdminLevel;
  /** Specific permission, if any. */
  permission?: string;
}

const ALL_TABS: AdminTabDef[] = [
  { id: 'overview', label: 'Overview', icon: Activity, minLevel: 'MODERATOR' },
  { id: 'students', label: 'Students', icon: Users, minLevel: 'DIRECTOR', permission: 'USER:READ' },
  { id: 'companies', label: 'Companies', icon: Building2, minLevel: 'DIRECTOR', permission: 'COMPANY:READ' },
  { id: 'experiences', label: 'Experiences', icon: FileText, minLevel: 'MODERATOR' },
  { id: 'users', label: 'Admin users', icon: UserCog, minLevel: 'SYSTEM_ADMIN' },
  { id: 'audit', label: 'Audit logs', icon: ClipboardList, minLevel: 'DIRECTOR', permission: 'AUDIT:READ' },
  { id: 'notifications', label: 'Notify', icon: Bell, minLevel: 'ASSOCIATE', permission: 'NOTIFICATION:SEND' },
];

const LEVEL_RANK: Record<AdminLevel, number> = { SYSTEM_ADMIN: 100, DIRECTOR: 70, ASSOCIATE: 45, MODERATOR: 20 };

/** Tabs this admin may open. UI convenience only: the backend enforces the same rules. */
export function visibleAdminTabs(adminLevel: AdminLevel | null, hasPermission: (p: string) => boolean): AdminTabDef[] {
  if (!adminLevel) return [];
  const rank = LEVEL_RANK[adminLevel] ?? 0;
  return ALL_TABS.filter(t => rank >= LEVEL_RANK[t.minLevel] && (!t.permission || hasPermission(t.permission)));
}
