import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { AllergyList } from './AllergyList';
import type { Allergy } from '../../types';

const penicillin: Allergy = {
  id: 1,
  patientId: 7,
  allergen: 'Penicillin',
  allergenType: 'MEDICATION',
  reaction: 'Hives',
  severity: 'SEVERE',
  status: 'ACTIVE',
  onsetDate: '2020-05-01',
  recordedAt: '2021-01-02T10:00:00',
  verifiedAt: '2021-01-03T10:00:00',
};

const peanuts: Allergy = {
  id: 2,
  patientId: 7,
  allergen: 'Peanuts',
  allergenType: 'FOOD',
  severity: 'MILD',
  status: 'ACTIVE',
  recordedAt: '2022-06-01T10:00:00',
};

const inactive: Allergy = { ...peanuts, id: 3, allergen: 'Latex', status: 'INACTIVE' };

describe('AllergyList', () => {
  it('compact view lists only active allergies with count', () => {
    render(<AllergyList allergies={[penicillin, peanuts, inactive]} compact />);

    expect(screen.getByText('2')).toBeInTheDocument();
    expect(screen.getByText('Penicillin')).toBeInTheDocument();
    expect(screen.getByText('Hives')).toBeInTheDocument();
    expect(screen.getByText('Peanuts')).toBeInTheDocument();
    expect(screen.queryByText('Latex')).not.toBeInTheDocument();
  });

  it('compact view shows NKDA when there are no active allergies', () => {
    render(<AllergyList allergies={[inactive]} compact />);
    expect(screen.getByText('NKDA')).toBeInTheDocument();
    expect(screen.getByText('No known drug allergies')).toBeInTheDocument();
  });

  it('full view groups medication and other allergies with details', () => {
    render(<AllergyList allergies={[penicillin, peanuts]} onUpdate={vi.fn()} />);

    expect(screen.getByText('Medication Allergies')).toBeInTheDocument();
    expect(screen.getByText('Other Allergies')).toBeInTheDocument();
    expect(screen.getByText('Reaction: Hives')).toBeInTheDocument();
    expect(screen.getByText('Onset: 05/01/2020')).toBeInTheDocument();
    expect(screen.getByText('Verified: 01/03/2021')).toBeInTheDocument();
    expect(screen.getByText('Food')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Document NKDA/ })).not.toBeInTheDocument();
  });

  it('full view without active allergies offers NKDA and add actions', async () => {
    const user = userEvent.setup();
    render(<AllergyList allergies={[]} onAdd={vi.fn()} />);

    expect(screen.getByText('No Known Drug Allergies')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Document NKDA/ })).toBeInTheDocument();

    await user.click(screen.getAllByRole('button', { name: /Add Allergy/ })[0]);
    expect(screen.getByPlaceholderText('Search or enter allergen...')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Save' }));
    expect(screen.queryByPlaceholderText('Search or enter allergen...')).not.toBeInTheDocument();
  });
});
