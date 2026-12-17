import type { Patient, Provider } from '../types';

export const provider: Provider = {
  id: 1,
  npi: '0000000001',
  firstName: 'Test',
  lastName: 'Provider',
  active: true,
};

export function makePatient(overrides: Partial<Patient> = {}): Patient {
  return {
    id: 7,
    mrn: 'MRN-TEST-7',
    firstName: 'Ana',
    lastName: 'Sample',
    dateOfBirth: '1980-02-03',
    gender: 'FEMALE',
    active: true,
    deceased: false,
    createdAt: '2026-01-01T00:00:00',
    updatedAt: '2026-01-01T00:00:00',
    ...overrides,
  };
}
