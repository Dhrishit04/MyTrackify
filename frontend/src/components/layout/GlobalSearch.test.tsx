import { afterEach, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import GlobalSearch from './GlobalSearch';
import type { Company } from '../../types';

vi.mock('../../services/companyService', async (orig) => ({
  ...(await orig<typeof import('../../services/companyService')>()),
  companyService: {
    getCompanies: () => Promise.resolve([
      { id: 1, name: 'Amazon', sector: 'Product', typicalRoles: ['SDE', 'Business Analyst'] },
      { id: 2, name: 'Deloitte', sector: 'Consulting', typicalRoles: ['Analyst'] },
      { id: 3, name: 'Google', sector: 'Product', typicalRoles: ['SDE'] },
    ] as Company[]),
  },
}));

afterEach(cleanup);

function Where() {
  const l = useLocation();
  return <output data-testid="where">{l.pathname + l.search}</output>;
}

function renderSearch() {
  render(
    <MemoryRouter initialEntries={['/dashboard']}>
      <GlobalSearch />
      <Routes><Route path="*" element={<Where />} /></Routes>
    </MemoryRouter>,
  );
  return screen.getByRole('combobox');
}

it('lists matching companies with the matched role as a hint', async () => {
  const input = renderSearch();
  fireEvent.focus(input);
  fireEvent.change(input, { target: { value: 'analyst' } });
  expect(await screen.findByText('Amazon')).toBeTruthy();
  expect(screen.getByText('Business Analyst')).toBeTruthy();
  expect(screen.getByText('Deloitte')).toBeTruthy();
  expect(screen.queryByText('Google')).toBeNull();
});

it('Enter on the last row searches interview experiences', async () => {
  const input = renderSearch();
  fireEvent.focus(input);
  fireEvent.change(input, { target: { value: 'dijkstra' } });
  await screen.findByText(/No companies match/);
  fireEvent.keyDown(input, { key: 'ArrowDown' });
  fireEvent.keyDown(input, { key: 'ArrowDown' });
  fireEvent.keyDown(input, { key: 'Enter' });
  expect(screen.getByTestId('where').textContent).toBe('/experiences?q=dijkstra');
});
