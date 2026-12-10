import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import ForgotPassword from './ForgotPassword';
import ResetPassword from './ResetPassword';
import { authService } from '../services/authService';

vi.mock('../components/layout/AuthShell', () => ({
  default: ({ title, children }: { title: string; children: React.ReactNode }) => <main><h1>{title}</h1>{children}</main>,
}));
vi.mock('../services/authService', () => ({ authService: { forgotPassword: vi.fn(), resetPassword: vi.fn() } }));
const auth = vi.mocked(authService);

beforeEach(() => { vi.resetAllMocks(); });
afterEach(cleanup);

function LoginStub() {
  return <p>login: {(useLocation().state as { notice: string }).notice}</p>;
}

const renderReset = (url: string) => render(
  <MemoryRouter initialEntries={[url]}>
    <Routes>
      <Route path="/reset-password" element={<ResetPassword />} />
      <Route path="/login" element={<LoginStub />} />
    </Routes>
  </MemoryRouter>,
);

it('forgot password shows the server answer instead of the form', async () => {
  auth.forgotPassword.mockResolvedValue('If that email has an account, a reset link is on its way.');
  render(<MemoryRouter><ForgotPassword /></MemoryRouter>);
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'a@b.co' } });
  fireEvent.click(screen.getByRole('button', { name: 'Email me a reset link' }));
  expect((await screen.findByRole('status')).textContent).toMatch(/reset link is on its way/);
  expect(auth.forgotPassword).toHaveBeenCalledWith('a@b.co');
});

it("reset refuses mismatched passwords without calling the server", () => {
  renderReset('/reset-password?token=abc');
  fireEvent.change(screen.getByLabelText('New password'), { target: { value: 'secret1' } });
  fireEvent.change(screen.getByLabelText('Repeat it'), { target: { value: 'secret2' } });
  fireEvent.click(screen.getByRole('button', { name: 'Change password' }));
  expect(screen.getByRole('alert').textContent).toBe("The passwords don't match.");
  expect(auth.resetPassword).not.toHaveBeenCalled();
});

it('reset sends the token from the link, then goes to sign in', async () => {
  auth.resetPassword.mockResolvedValue();
  renderReset('/reset-password?token=abc');
  fireEvent.change(screen.getByLabelText('New password'), { target: { value: 'secret1' } });
  fireEvent.change(screen.getByLabelText('Repeat it'), { target: { value: 'secret1' } });
  fireEvent.click(screen.getByRole('button', { name: 'Change password' }));
  expect(await screen.findByText('login: Password changed. Sign in with the new one.')).toBeTruthy();
  expect(auth.resetPassword).toHaveBeenCalledWith('abc', 'secret1');
});

it('reset shows why an expired link failed', async () => {
  auth.resetPassword.mockRejectedValue({ response: { data: { message: 'This reset link is invalid or has expired' } } });
  renderReset('/reset-password?token=old');
  fireEvent.change(screen.getByLabelText('New password'), { target: { value: 'secret1' } });
  fireEvent.change(screen.getByLabelText('Repeat it'), { target: { value: 'secret1' } });
  fireEvent.click(screen.getByRole('button', { name: 'Change password' }));
  expect(await screen.findByText('This reset link is invalid or has expired')).toBeTruthy();
});

it('a link without a token says so', () => {
  renderReset('/reset-password');
  expect(screen.getByRole('alert').textContent).toMatch(/missing its reset token/);
});
