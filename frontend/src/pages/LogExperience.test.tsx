import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import LogExperience from './LogExperience';
import { experienceService } from '../services/experienceService';
import type { Company } from '../types';

vi.mock('../services/companyService', () => ({
  companyService: {
    getCompanies: () => Promise.resolve([
      { id: 7, name: 'Adobe', sector: 'Product', typicalRoles: [] },
      { id: 9, name: 'Zomato', sector: 'Product', typicalRoles: [] },
    ] as unknown as Company[]),
  },
}));
vi.mock('../services/experienceService', () => ({ experienceService: { logExperience: vi.fn() } }));
const logExperience = vi.mocked(experienceService.logExperience);

beforeEach(() => { logExperience.mockReset(); });
afterEach(cleanup);

const QUESTIONS = 'Two pointers on a sorted array, then a BFS shortest path on a grid with walls.';

async function fillAndReachReview() {
  render(<MemoryRouter><LogExperience /></MemoryRouter>);
  fireEvent.change(screen.getByPlaceholderText('Search companies...'), { target: { value: 'ado' } });
  fireEvent.click(await screen.findByRole('button', { name: /Adobe/ }));
  fireEvent.change(document.getElementById('app-date')!, { target: { value: '2026-03-02' } });
  fireEvent.click(screen.getByText('Next'));

  fireEvent.change(screen.getByPlaceholderText('Describe the questions asked in detail...'), { target: { value: QUESTIONS } });
  fireEvent.click(screen.getByRole('button', { name: 'Graphs' }));
  fireEvent.click(screen.getByText('Next'));
}

it("won't leave step 1 without a company and a date", async () => {
  render(<MemoryRouter><LogExperience /></MemoryRouter>);
  fireEvent.click(screen.getByText('Next'));
  expect(await screen.findByText('Please select a company')).toBeTruthy();
  expect(screen.getByText('Please enter the application date')).toBeTruthy();
});

it("won't leave the rounds step with short questions or no topic", async () => {
  render(<MemoryRouter><LogExperience /></MemoryRouter>);
  fireEvent.click(await screen.findByRole('button', { name: /Zomato/ }));
  fireEvent.change(document.getElementById('app-date')!, { target: { value: '2026-03-02' } });
  fireEvent.click(screen.getByText('Next'));
  fireEvent.change(screen.getByPlaceholderText('Describe the questions asked in detail...'), { target: { value: 'too short' } });
  fireEvent.click(screen.getByText('Next'));
  expect(screen.getByText(/min 50 characters/)).toBeTruthy();
  expect(screen.getByText(/Please select at least one topic/)).toBeTruthy();
});

it('submits the whole experience', async () => {
  logExperience.mockResolvedValue({ message: 'ok' });
  await fillAndReachReview();
  fireEvent.click(screen.getByText('Submit Experience'));

  expect(await screen.findByText(/Thank you for sharing/)).toBeTruthy();
  expect(logExperience).toHaveBeenCalledWith({
    companyId: 7,
    applicationType: 'On-Campus',
    applicationDate: '2026-03-02',
    finalOutcome: 'In Progress',
    rounds: [expect.objectContaining({ roundNumber: 1, questionsAsked: QUESTIONS, topics: ['Graphs'] })],
  });
});

it("shows the server's reason when it refuses, e.g. the rate limit", async () => {
  logExperience.mockRejectedValue({ response: { data: { message: 'Too many attempts. Try again in a minute.' } } });
  await fillAndReachReview();
  fireEvent.click(screen.getByText('Submit Experience'));
  expect(await screen.findByText('Too many attempts. Try again in a minute.')).toBeTruthy();
});
