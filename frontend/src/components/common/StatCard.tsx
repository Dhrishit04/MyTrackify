import type { ReactNode } from 'react';

interface StatCardProps {
  title: string;
  value: number | string;
  icon?: ReactNode;
  trend?: { value: number; label: string };
  suffix?: string;
  // Kept for call-site compatibility; the quiet theme doesn't colour-code KPI cells.
  color?: 'primary' | 'accent' | 'success' | 'warning' | 'danger';
  delay?: number;
}

export default function StatCard({ title, value, icon, trend, suffix = '' }: StatCardProps) {
  return (
    <div className="glass h-full rounded-lg px-4 py-3.5">
      <div className="flex items-center justify-between">
        <span className="label-mono">{title}</span>
        {icon && <span className="text-surface-500 [&>svg]:h-4 [&>svg]:w-4">{icon}</span>}
      </div>
      <div className="mt-2 flex items-baseline gap-1">
        <span className="font-mono text-2xl font-medium tabular-nums text-surface-100">{value}</span>
        {suffix && <span className="text-sm text-surface-400">{suffix}</span>}
      </div>
      {trend && (
        <p className={`mt-1 font-mono text-xs ${trend.value > 0 ? 'text-success-400' : trend.value < 0 ? 'text-danger-400' : 'text-surface-400'}`}>
          {trend.value > 0 ? '+' : ''}{trend.value}% <span className="text-surface-500">{trend.label}</span>
        </p>
      )}
    </div>
  );
}
