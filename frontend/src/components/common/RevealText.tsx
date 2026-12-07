import type { ElementType } from 'react';

interface Props {
  text: string;
  as?: ElementType;
  className?: string;
  // Accepted for call-site compatibility; the text no longer animates per word.
  mode?: 'words' | 'chars';
  stagger?: number;
  delay?: number;
}

export default function RevealText({ text, as: Tag = 'p', className = '' }: Props) {
  return <Tag className={className}>{text}</Tag>;
}
