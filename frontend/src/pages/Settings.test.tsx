import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import Settings from './Settings';
import { studentService } from '../services/studentService';

const logout = vi.fn();
vi.mock('../hooks/useAuth', () => ({ useAuth: () => ({ logout }) }));
vi.mock('../services/studentService', () => ({
  studentService: { getSettings: vi.fn(), updateSettings: vi.fn(), exportData: vi.fn(), deleteAccount: vi.fn() },
}));
const svc = vi.mocked(studentService);

beforeEach(() => {
  vi.resetAllMocks();
  svc.getSettings.mockResolvedValue({ emailInstant: false, emailDigest: true, emailAvailable: true });
});
afterEach(cleanup);

const renderPage = () => render(<MemoryRouter><Settings /></MemoryRouter>);
const instantSwitch = () => screen.getByRole('switch', { name: 'New experiences at saved companies' });

it('shows the saved preferences and saves a toggle', async () => {
  svc.updateSettings.mockResolvedValue({ emailInstant: true, emailDigest: true, emailAvailable: true });
  renderPage();
  await waitFor(() => expect(instantSwitch().getAttribute('aria-checked')).toBe('false'));
  expect(screen.getByRole('switch', { name: 'Weekly digest' }).getAttribute('aria-checked')).toBe('true');

  fireEvent.click(instantSwitch());
  expect(instantSwitch().getAttribute('aria-checked')).toBe('true'); // optimistic
  expect(svc.updateSettings).toHaveBeenCalledWith({ emailInstant: true, emailDigest: true });
});

it('rolls a toggle back when saving fails', async () => {
  svc.updateSettings.mockRejectedValue(new Error('500'));
  renderPage();
  await waitFor(() => expect(instantSwitch().hasAttribute('disabled')).toBe(false));

  fireEvent.click(instantSwitch());
  expect(await screen.findByRole('alert')).toHaveProperty('textContent', "Couldn't save that. Try again.");
  expect(instantSwitch().getAttribute('aria-checked')).toBe('false');
});

it('warns when the server has no email set up', async () => {
  svc.getSettings.mockResolvedValue({ emailInstant: false, emailDigest: false, emailAvailable: false });
  renderPage();
  expect(await screen.findByText(/no email set up yet/)).toBeTruthy();
});

it('needs the password and the checkbox before deleting, and shows the server error', async () => {
  svc.deleteAccount.mockRejectedValue({ response: { data: { message: "That password isn't right" } } });
  renderPage();
  const button = screen.getByRole('button', { name: 'Delete my account' }) as HTMLButtonElement;
  expect(button.disabled).toBe(true);

  fireEvent.change(screen.getByLabelText('Confirm with your password'), { target: { value: 'wrong' } });
  expect(button.disabled).toBe(true);
  fireEvent.click(screen.getByLabelText(/deletes my data for good/));
  expect(button.disabled).toBe(false);

  fireEvent.click(button);
  expect(await screen.findByText("That password isn't right")).toBeTruthy();
  expect(svc.deleteAccount).toHaveBeenCalledWith('wrong');
  expect(logout).not.toHaveBeenCalled();
});

it('logs out after deleting the account', async () => {
  svc.deleteAccount.mockResolvedValue();
  renderPage();
  fireEvent.change(screen.getByLabelText('Confirm with your password'), { target: { value: 'right1' } });
  fireEvent.click(screen.getByLabelText(/deletes my data for good/));
  fireEvent.click(screen.getByRole('button', { name: 'Delete my account' }));
  await waitFor(() => expect(logout).toHaveBeenCalled());
});
