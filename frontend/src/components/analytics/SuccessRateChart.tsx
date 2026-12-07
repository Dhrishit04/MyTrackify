import { BarChart, Bar, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer, Cell } from 'recharts';
import type { RoundStats } from '../../types';

interface SuccessRateChartProps {
  data: RoundStats[];
  title?: string;
}

interface TooltipPayload {
  payload: {
    roundNumber: number;
    roundType: string;
    totalAttempts: number;
    passedCount: number;
    failedCount: number;
    eliminationRate: number;
  };
  value: number;
}

const CustomTooltip = ({ active, payload, label }: { active?: boolean; payload?: TooltipPayload[]; label?: string }) => {
  if (active && payload && payload.length) {
    const data = payload[0].payload;
    return (
      <div className="glass-strong glass-menu rounded-lg p-3 border border-white/10">
        <p className="text-sm font-semibold text-white mb-1">{label}</p>
        <p className="text-xs text-surface-300">Total Attempts: {data.totalAttempts}</p>
        <p className="text-xs text-success-400">Passed: {data.passedCount}</p>
        <p className="text-xs text-danger-400">Failed: {data.failedCount}</p>
        <p className="text-xs text-warning-400 mt-1 font-medium">Elimination Rate: {data.eliminationRate}%</p>
      </div>
    );
  }
  return null;
};

export default function SuccessRateChart({ data, title }: SuccessRateChartProps) {
  const chartData = data.map(d => ({
    ...d,
    name: `R${d.roundNumber}: ${d.roundType}`,
    shortName: `Round ${d.roundNumber}`,
  }));

  const getBarColor = (eliminationRate: number) => {
    if (eliminationRate >= 60) return '#e5484d';
    if (eliminationRate >= 40) return '#e5a50a';
    return '#4cc38a';
  };

  return (
    <div className="glass rounded-lg p-5 border border-white/5">
      {title && <h3 className="text-sm font-medium text-surface-100 mb-4">{title}</h3>}
      <div className="w-full min-h-[280px]">
        <ResponsiveContainer width="100%" height={280}>
        <BarChart data={chartData} margin={{ top: 5, right: 20, left: 0, bottom: 5 }}>
          <CartesianGrid strokeDasharray="3 3" stroke="#1f1f22" />
          <XAxis
            dataKey="shortName"
            tick={{ fill: '#7c7c83', fontSize: 11, fontFamily: 'Geist Mono' }}
            axisLine={{ stroke: '#2e2e33' }}
          />
          <YAxis
            tick={{ fill: '#7c7c83', fontSize: 11, fontFamily: 'Geist Mono' }}
            axisLine={{ stroke: '#2e2e33' }}
            domain={[0, 100]}
            unit="%"
          />
          <Tooltip content={<CustomTooltip />} cursor={{ fill: 'rgba(255,255,255,0.03)' }} />
          <Bar dataKey="eliminationRate" radius={[8, 8, 0, 0]} maxBarSize={60}>
            {chartData.map((entry, index) => (
              <Cell key={`cell-${index}`} fill={getBarColor(entry.eliminationRate)} fillOpacity={0.85} />
            ))}
          </Bar>
        </BarChart>
      </ResponsiveContainer>
      </div>
    </div>
  );
}
