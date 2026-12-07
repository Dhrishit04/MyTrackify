interface BadgeProps {
  variant: 'selected' | 'rejected' | 'in-progress' | 'withdrew' | 'passed' | 'failed' | 'pending' | 'verified' | 'sector';
  children: React.ReactNode;
  size?: 'sm' | 'md';
}

const DOT: Record<BadgeProps['variant'], string> = {
  selected: 'bg-success-400',
  passed: 'bg-success-400',
  rejected: 'bg-danger-400',
  failed: 'bg-danger-400',
  'in-progress': 'bg-warning-400',
  pending: 'bg-warning-400',
  withdrew: 'bg-surface-500',
  verified: 'bg-primary-400',
  sector: '',
};

// Status = dot + label on a hairline pill. Sector tags get no dot.
export default function Badge({ variant, children, size = 'sm' }: BadgeProps) {
  const dot = DOT[variant] ?? '';
  return (
    <span
      className={`inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border border-white/10 bg-white/[0.04] text-surface-200 ${
        size === 'sm' ? 'px-2 py-0.5 text-[11px]' : 'px-2.5 py-0.5 text-xs'
      }`}
    >
      {dot && <span className={`h-1.5 w-1.5 rounded-full ${dot}`} />}
      {children}
    </span>
  );
}
