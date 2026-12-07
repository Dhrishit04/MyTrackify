import type { CSSProperties, ElementType, HTMLAttributes, ReactNode } from 'react';

interface RevealProps extends HTMLAttributes<HTMLElement> {
  children: ReactNode;
  as?: ElementType;
  delay?: number;
}

// Short fade-in on mount. Delay is capped so long lists don't trickle in.
export default function Reveal({ children, as: Tag = 'div', delay = 0, className = '', style, ...rest }: RevealProps) {
  return (
    <Tag
      className={`animate-fade-in ${className}`}
      style={{ animationDelay: `${Math.min(delay, 150)}ms`, ...style } as CSSProperties}
      {...rest}
    >
      {children}
    </Tag>
  );
}
