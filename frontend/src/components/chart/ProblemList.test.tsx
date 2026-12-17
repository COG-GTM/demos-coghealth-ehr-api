import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ProblemList } from './ProblemList';
import type { Problem } from '../../types';

function problem(id: number, overrides: Partial<Problem> = {}): Problem {
  return {
    id,
    patientId: 7,
    icdCode: `E11.${id}`,
    icdDescription: `Condition ${id}`,
    description: `Condition ${id}`,
    status: 'ACTIVE',
    isPrincipal: false,
    isChronic: false,
    recordedAt: '2026-01-01T00:00:00',
    ...overrides,
  };
}

describe('ProblemList', () => {
  it('compact view lists up to five active problems', () => {
    const problems = [1, 2, 3, 4, 5, 6, 7].map((id) => problem(id, { onsetDate: id === 1 ? '2019-04-02' : undefined }));
    render(<ProblemList problems={[...problems, problem(8, { status: 'RESOLVED' })]} compact />);

    expect(screen.getByText('7')).toBeInTheDocument();
    expect(screen.getByText('E11.5')).toBeInTheDocument();
    expect(screen.queryByText('E11.6')).not.toBeInTheDocument();
    expect(screen.getByText('+2 more')).toBeInTheDocument();
    expect(screen.getByText('Onset: 04/02/2019')).toBeInTheDocument();
  });

  it('compact view shows empty message', () => {
    render(<ProblemList problems={[problem(1, { status: 'INACTIVE' })]} compact />);
    expect(screen.getByText('No active problems')).toBeInTheDocument();
  });

  it('filters active, resolved and all problems', async () => {
    const user = userEvent.setup();
    render(
      <ProblemList
        problems={[
          problem(1, { isChronic: true, isPrincipal: true, notes: 'Diet controlled', onsetDate: '2020-01-01' }),
          problem(2, { status: 'RESOLVED' }),
          problem(3, { status: 'INACTIVE' }),
        ]}
        onUpdate={vi.fn()}
      />
    );

    expect(screen.getByText('Active (1)')).toBeInTheDocument();
    expect(screen.getByText('Resolved (2)')).toBeInTheDocument();
    expect(screen.getByText('All (3)')).toBeInTheDocument();
    expect(screen.getByText('Chronic')).toBeInTheDocument();
    expect(screen.getByText('Principal')).toBeInTheDocument();
    expect(screen.getByText('Diet controlled')).toBeInTheDocument();
    expect(screen.getByText('01/01/2020')).toBeInTheDocument();
    expect(screen.queryByText('E11.2')).not.toBeInTheDocument();

    await user.click(screen.getByText('Resolved (2)'));
    expect(screen.getByText('E11.2')).toBeInTheDocument();
    expect(screen.getByText('E11.3')).toBeInTheDocument();
    expect(screen.queryByText('E11.1')).not.toBeInTheDocument();
    expect(screen.getAllByText('--')).toHaveLength(2);

    await user.click(screen.getByText('All (3)'));
    expect(screen.getAllByRole('row')).toHaveLength(4);
  });

  it('shows filter-specific empty states and add modal', async () => {
    const user = userEvent.setup();
    render(<ProblemList problems={[]} onAdd={vi.fn()} />);

    expect(screen.getByText('No active problems on file')).toBeInTheDocument();
    await user.click(screen.getByText('Resolved (0)'));
    expect(screen.getByText('No problems match the current filter')).toBeInTheDocument();

    await user.click(screen.getAllByRole('button', { name: /Add Problem/ })[0]);
    expect(screen.getByPlaceholderText('Search for diagnosis...')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(screen.queryByPlaceholderText('Search for diagnosis...')).not.toBeInTheDocument();
  });
});
