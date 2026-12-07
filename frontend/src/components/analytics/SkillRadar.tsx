import { RadarChart, Radar, PolarGrid, PolarAngleAxis, PolarRadiusAxis, ResponsiveContainer, Legend } from 'recharts';

interface SkillDataPoint {
  subject: string;
  you: number;
  target?: number;
  fullMark: number;
}

interface SkillRadarProps {
  data: SkillDataPoint[];
  title?: string;
}

export default function SkillRadar({ data, title }: SkillRadarProps) {
  return (
    <div className="glass rounded-lg p-5 border border-white/5">
      {title && <h3 className="text-sm font-medium text-surface-100 mb-4">{title}</h3>}
      <div className="w-full min-h-[320px]">
        <ResponsiveContainer width="100%" height={320}>
        <RadarChart data={data} cx="50%" cy="50%" outerRadius="70%">
          <PolarGrid stroke="#232326" />
          <PolarAngleAxis
            dataKey="subject"
            tick={{ fill: '#a1a1a6', fontSize: 11, fontFamily: 'Geist Mono' }}
          />
          <PolarRadiusAxis
            tick={{ fill: '#55555b', fontSize: 10, fontFamily: 'Geist Mono' }}
            axisLine={false}
            domain={[0, 10]}
          />
          <Radar
            name="Your Skills"
            dataKey="you"
            stroke="#7aa2ff"
            fill="#7aa2ff"
            fillOpacity={0.25}
            strokeWidth={2}
          />
          {data.some(d => d.target != null) && <Radar
            name="Target (Successful Students)"
            dataKey="target"
            stroke="#4cc38a"
            fill="#4cc38a"
            fillOpacity={0.1}
            strokeWidth={2}
            strokeDasharray="4 4"
          />}
          <Legend
            wrapperStyle={{ fontSize: '12px', color: '#7c7c83' }}
          />
        </RadarChart>
      </ResponsiveContainer>
      </div>
    </div>
  );
}
