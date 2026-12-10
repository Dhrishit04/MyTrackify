import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, useLocation } from 'react-router-dom';
import ExperienceSearch from './ExperienceSearch';
import { experienceService } from '../services/experienceService';
import type { SearchResult } from '../types';

vi.mock('../services/experienceService', () => ({ experienceService: { search: vi.fn(), setHelpful: vi.fn() } }));
const search = vi.mocked(experienceService.search);

const result = (over: Partial<SearchResult> = {}): SearchResult => ({
  items: [], total: 0, page: 0, pageSize: 10, engine: 'database',
  facets: { topic: [{ value: 'Graphs', label: 'Graphs', count: 4 }, { value: 'SQL', label: 'SQL', count: 2 }] },
  ...over,
});

beforeEach(() => { search.mockReset(); });
afterEach(cleanup);

function Where() {
  const l = useLocation();
  return <output data-testid="where">{l.search}</output>;
}

const renderAt = (url: string) => render(
  <MemoryRouter initialEntries={[url]}><ExperienceSearch /><Where /></MemoryRouter>,
);

it('searches with the query from the URL and shows the total', async () => {
  search.mockResolvedValue(result({ total: 12, engine: 'elasticsearch' }));
  renderAt('/experiences?q=dijkstra');
  expect(await screen.findByText('12 experiences · ranked by Elasticsearch')).toBeTruthy();
  expect(search).toHaveBeenCalledWith(expect.objectContaining({ q: 'dijkstra' }));
  expect((screen.getByLabelText('Search interview experiences') as HTMLInputElement).value).toBe('dijkstra');
});

it('topic filters stack in the URL and clear back out', async () => {
  search.mockResolvedValue(result({ total: 1 }));
  renderAt('/experiences');
  fireEvent.click(await screen.findByRole('button', { name: /Graphs/ }));
  await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('?topic=Graphs'));
  fireEvent.click(await screen.findByRole('button', { name: /^SQL/ }));
  await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('?topic=Graphs&topic=SQL'));
  expect(search).toHaveBeenLastCalledWith(expect.objectContaining({ topic: ['Graphs', 'SQL'] }));

  fireEvent.click(screen.getByRole('button', { name: 'Clear filters' }));
  await waitFor(() => expect(screen.getByTestId('where').textContent).toBe(''));
});

it('typing updates ?q= after a pause and goes back to the first page', async () => {
  search.mockResolvedValue(result());
  renderAt('/experiences?page=3');
  fireEvent.change(screen.getByLabelText('Search interview experiences'), { target: { value: 'joins ' } });
  await waitFor(() => expect(screen.getByTestId('where').textContent).toBe('?q=joins'));
});

it('says so when search is down', async () => {
  search.mockRejectedValue(new Error('503'));
  renderAt('/experiences');
  expect((await screen.findByRole('alert')).textContent).toMatch(/isn't available right now/);
});

it('tells the student when nothing matches', async () => {
  search.mockResolvedValue(result());
  renderAt('/experiences?q=zzz');
  expect(await screen.findByText(/Nothing matches/)).toBeTruthy();
});
