import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { PatientSearch } from './PatientSearch';
import { makePatient } from '../../test/fixtures';
import type { Patient } from '../../types';

const navigate = vi.fn();
const searchState: { data?: Patient[]; isLoading: boolean; lastQuery?: string } = { isLoading: false };

vi.mock('react-router-dom', async (importOriginal) => {
  const actual = await importOriginal<typeof import('react-router-dom')>();
  return { ...actual, useNavigate: () => navigate };
});

vi.mock('../../hooks', () => ({
  usePatientSearch: (query: string) => {
    searchState.lastQuery = query;
    return { data: searchState.data, isLoading: searchState.isLoading };
  },
}));

function renderSearch(onSelect?: (patient: Patient) => void) {
  render(
    <MemoryRouter>
      <PatientSearch onSelect={onSelect} placeholder="Find patient" />
    </MemoryRouter>
  );
  return screen.getByPlaceholderText('Find patient');
}

describe('PatientSearch', () => {
  beforeEach(() => {
    navigate.mockReset();
    searchState.data = undefined;
    searchState.isLoading = false;
  });

  it('does not open results for queries shorter than two characters', async () => {
    const user = userEvent.setup();
    searchState.data = [makePatient()];
    await user.type(renderSearch(), 'S');
    expect(screen.queryByText('Sample, Ana')).not.toBeInTheDocument();
    expect(searchState.lastQuery).toBe('S');
  });

  it('shows a loading message while searching', async () => {
    const user = userEvent.setup();
    searchState.isLoading = true;
    await user.type(renderSearch(), 'Sa');
    expect(screen.getByText('Searching...')).toBeInTheDocument();
  });

  it('shows no-results message', async () => {
    const user = userEvent.setup();
    searchState.data = [];
    await user.type(renderSearch(), 'Zz');
    expect(screen.getByText('No patients found for "Zz"')).toBeInTheDocument();
  });

  it('navigates to the patient chart when no onSelect is given', async () => {
    const user = userEvent.setup();
    searchState.data = [makePatient({ middleName: 'Lee' })];
    const input = renderSearch();

    await user.type(input, 'Sam');
    expect(screen.getByText('Sample, Ana Lee')).toBeInTheDocument();
    expect(screen.getByText(/MRN: MRN-TEST-7/)).toBeInTheDocument();
    expect(screen.getByText(/DOB: 02\/03\/1980/)).toBeInTheDocument();

    await user.click(screen.getByText('Sample, Ana Lee'));
    expect(navigate).toHaveBeenCalledWith('/patients/7');
    expect(input).toHaveValue('');
  });

  it('calls onSelect instead of navigating', async () => {
    const user = userEvent.setup();
    const patient = makePatient();
    searchState.data = [patient];
    const onSelect = vi.fn();
    await user.type(renderSearch(onSelect), 'Sam');

    await user.click(screen.getByText('Sample, Ana'));
    expect(onSelect).toHaveBeenCalledWith(patient);
    expect(navigate).not.toHaveBeenCalled();
  });

  it('clears the query and closes on outside click', async () => {
    const user = userEvent.setup();
    searchState.data = [makePatient()];
    const input = renderSearch();

    await user.type(input, 'Sam');
    fireEvent.mouseDown(document.body);
    expect(screen.queryByText('Sample, Ana')).not.toBeInTheDocument();

    await user.tab();
    await user.click(input);
    expect(screen.getByText('Sample, Ana')).toBeInTheDocument();
    await user.click(screen.getAllByRole('button')[0]);
    expect(input).toHaveValue('');
    expect(input).toHaveFocus();
  });
});
