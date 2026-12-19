import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import VerifyEmail from './VerifyEmail';
import VerifyEmailBanner from '../components/layout/VerifyEmailBanner';
import { authService } from '../services/authService';
import { useAuth } from '../hooks/useAuth';

vi.mock('../components/layout/AuthShell', () => ({
  default: ({ title, children }: { title: string; children: React.ReactNode }) => <main><h1>{title}</h1>{children}</main>,
}));
vi.mock('../services/authService', () => ({ authService: { verifyEmail: vi.fn(), resendVerification: vi.fn() } }));
vi.mock('../hooks/useAuth', () => ({ useAuth: vi.fn() }));
const auth = vi.mocked(authService);
const markEmailVerified = vi.fn();

function signedIn(emailVerified: boolean | undefined) {
  vi.mocked(useAuth).mockReturnValue(
    { user: { emailVerified }, isAuthenticated: true, markEmailVerified } as unknown as ReturnType<typeof useAuth>);
}

beforeEach(() => { vi.resetAllMocks(); signedIn(false); });
afterEach(cleanup);

const open = (url: string) => render(<MemoryRouter initialEntries={[url]}><VerifyEmail /></MemoryRouter>);

it('confirms the token from the link once and marks the signed-in user verified', async () => {
  auth.verifyEmail.mockResolvedValue('Email confirmed. You can share experiences now.');
  open('/verify-email?token=abc');
  expect((await screen.findByRole('status')).textContent).toMatch(/Email confirmed/);
  expect(auth.verifyEmail).toHaveBeenCalledTimes(1);
  expect(auth.verifyEmail).toHaveBeenCalledWith('abc');
  expect(markEmailVerified).toHaveBeenCalled();
});

it("shows the server's reason when the link doesn't work", async () => {
  auth.verifyEmail.mockRejectedValue({ response: { data: { message: 'This confirmation link is invalid or was already used' } } });
  open('/verify-email?token=used');
  expect((await screen.findByRole('alert')).textContent).toMatch(/already used/);
  expect(markEmailVerified).not.toHaveBeenCalled();
});

it('says so when the link has no token, without calling the server', () => {
  open('/verify-email');
  expect(screen.getByRole('alert').textContent).toMatch(/missing/);
  expect(auth.verifyEmail).not.toHaveBeenCalled();
});

it('banner asks unconfirmed students to confirm and can resend the link', async () => {
  auth.resendVerification.mockResolvedValue('A new confirmation link is on its way.');
  render(<VerifyEmailBanner />);
  fireEvent.click(screen.getByRole('button', { name: 'Send a new link' }));
  expect((await screen.findByRole('status')).textContent).toMatch(/on its way/);
});

it('banner stays away once the email is confirmed, or for sessions from before confirmation existed', () => {
  signedIn(true);
  const { container, rerender } = render(<VerifyEmailBanner />);
  expect(container.textContent).toBe('');
  signedIn(undefined);
  rerender(<VerifyEmailBanner />);
  expect(container.textContent).toBe('');
});
