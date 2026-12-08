import { afterEach, beforeAll, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import Select from './Select';

beforeAll(() => { Element.prototype.scrollIntoView = () => {}; });
afterEach(cleanup);

const options = [{ value: 'a', label: 'Alpha' }, { value: 'b', label: 'Beta' }, { value: 'c', label: 'Gamma' }];

it('opens from the keyboard, moves with arrows and picks with Enter', () => {
  const onChange = vi.fn();
  render(<Select value="a" onChange={onChange} options={options} aria-label="Letter" id="letter" />);
  const button = screen.getByRole('combobox', { name: 'Letter' });

  fireEvent.keyDown(button, { key: 'ArrowDown' });
  expect(screen.getByRole('listbox')).toBeTruthy();
  fireEvent.keyDown(button, { key: 'ArrowDown' });
  fireEvent.keyDown(button, { key: 'ArrowDown' });
  fireEvent.keyDown(button, { key: 'Enter' });

  expect(onChange).toHaveBeenCalledWith('c');
  expect(screen.queryByRole('listbox')).toBeNull();
});

it('closes on Escape without changing the value', () => {
  const onChange = vi.fn();
  render(<Select value="b" onChange={onChange} options={options} aria-label="Letter" />);
  const button = screen.getByRole('combobox', { name: 'Letter' });
  fireEvent.keyDown(button, { key: 'Enter' });
  fireEvent.keyDown(button, { key: 'Escape' });
  expect(screen.queryByRole('listbox')).toBeNull();
  expect(onChange).not.toHaveBeenCalled();
});
