import type { ButtonHTMLAttributes, ReactNode } from 'react';

// Kept as a plain button so existing call sites don't change.
interface Props extends ButtonHTMLAttributes<HTMLButtonElement> {
  children: ReactNode;
}

export default function MagneticButton({ children, type = 'submit', ...rest }: Props) {
  return (
    <button type={type} {...rest}>
      {children}
    </button>
  );
}
