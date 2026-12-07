import { useEffect, useRef, useState, type KeyboardEvent } from 'react';
import { createPortal } from 'react-dom';
import { Check, ChevronDown } from 'lucide-react';

export interface SelectOption {
  value: string;
  label: string;
}

interface SelectProps {
  value: string;
  onChange: (value: string) => void;
  options: SelectOption[];
  placeholder?: string;
  id?: string;
  className?: string;
  'aria-label'?: string;
}

const MENU_MAX = 260;

/**
 * Themed replacement for <select>. The native popup is drawn by the OS, so it
 * ignores our styling and can open detached from the field. The menu is portalled
 * to <body> so glass cards (each its own stacking context) can't clip or cover it.
 */
export default function Select({ value, onChange, options, placeholder = 'Select…', id, className = '', ...rest }: SelectProps) {
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(0);
  const [pos, setPos] = useState<{ left: number; width: number; top?: number; bottom?: number }>({ left: 0, width: 0 });
  const btnRef = useRef<HTMLButtonElement>(null);
  const menuRef = useRef<HTMLUListElement>(null);
  const selected = options.find(o => o.value === value);
  const listId = `${id ?? 'select'}-listbox`;

  const openMenu = () => {
    const r = btnRef.current!.getBoundingClientRect();
    const below = window.innerHeight - r.bottom > MENU_MAX || r.top < MENU_MAX;
    setPos(below
      ? { left: r.left, width: r.width, top: r.bottom + 6 }
      : { left: r.left, width: r.width, bottom: window.innerHeight - r.top + 6 });
    setActive(Math.max(0, options.findIndex(o => o.value === value)));
    setOpen(true);
  };

  const choose = (v: string) => {
    onChange(v);
    setOpen(false);
    btnRef.current?.focus();
  };

  useEffect(() => {
    if (!open) return;
    const outside = (e: Event) => {
      const t = e.target as Node;
      if (!btnRef.current?.contains(t) && !menuRef.current?.contains(t)) setOpen(false);
    };
    const close = () => setOpen(false);
    document.addEventListener('mousedown', outside);
    window.addEventListener('scroll', outside, true);
    window.addEventListener('resize', close);
    return () => {
      document.removeEventListener('mousedown', outside);
      window.removeEventListener('scroll', outside, true);
      window.removeEventListener('resize', close);
    };
  }, [open]);

  useEffect(() => {
    if (open) menuRef.current?.children[active]?.scrollIntoView({ block: 'nearest' });
  }, [open, active]);

  const onKeyDown = (e: KeyboardEvent) => {
    if (!open) {
      if (['ArrowDown', 'ArrowUp', 'Enter', ' '].includes(e.key)) { e.preventDefault(); openMenu(); }
      return;
    }
    if (e.key === 'Escape' || e.key === 'Tab') setOpen(false);
    else if (e.key === 'ArrowDown') { e.preventDefault(); setActive(i => Math.min(i + 1, options.length - 1)); }
    else if (e.key === 'ArrowUp') { e.preventDefault(); setActive(i => Math.max(i - 1, 0)); }
    else if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); if (options[active]) choose(options[active].value); }
  };

  return (
    <>
      <button
        ref={btnRef}
        type="button"
        id={id}
        role="combobox"
        aria-haspopup="listbox"
        aria-expanded={open}
        aria-controls={listId}
        aria-activedescendant={open ? `${listId}-${active}` : undefined}
        aria-label={rest['aria-label']}
        onClick={() => (open ? setOpen(false) : openMenu())}
        onKeyDown={onKeyDown}
        className={`input-dark flex items-center justify-between gap-2 text-left cursor-pointer ${className}`}
      >
        <span className={`truncate ${selected ? '' : 'text-surface-500'}`}>{selected?.label ?? placeholder}</span>
        <ChevronDown className={`h-4 w-4 shrink-0 text-surface-400 transition-transform ${open ? 'rotate-180' : ''}`} />
      </button>
      {open && createPortal(
        <div
          style={{ position: 'fixed', left: pos.left, top: pos.top, bottom: pos.bottom, minWidth: pos.width }}
          className="glass-strong glass-menu z-[100] !rounded-2xl text-sm animate-scale-in"
        >
        <ul ref={menuRef} id={listId} role="listbox" style={{ maxHeight: MENU_MAX }} className="overflow-y-auto p-1.5">
          {options.map((o, i) => (
            <li
              key={o.value}
              id={`${listId}-${i}`}
              role="option"
              aria-selected={o.value === value}
              onMouseEnter={() => setActive(i)}
              onMouseDown={e => e.preventDefault()}
              onClick={() => choose(o.value)}
              className={`flex cursor-pointer items-center justify-between gap-3 rounded-full px-3 py-2 ${i === active ? 'bg-white/10 text-surface-50' : 'text-surface-300'}`}
            >
              <span className="whitespace-nowrap">{o.label}</span>
              {o.value === value && <Check className="h-3.5 w-3.5 text-surface-100" />}
            </li>
          ))}
        </ul>
        </div>,
        document.body,
      )}
    </>
  );
}
