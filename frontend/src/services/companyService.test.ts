import { expect, it } from 'vitest';
import { matchesCompany } from './companyService';
import type { Company } from '../types';

const amazon = { name: 'Amazon', sector: 'Product', typicalRoles: ['SDE', 'Business Analyst'] } as Company;

it('matches name, sector or role, ignoring case and spaces', () => {
  expect(matchesCompany(amazon, 'amaz')).toBe(true);
  expect(matchesCompany(amazon, ' product ')).toBe(true);
  expect(matchesCompany(amazon, 'analyst')).toBe(true);
  expect(matchesCompany(amazon, 'quant')).toBe(false);
});
