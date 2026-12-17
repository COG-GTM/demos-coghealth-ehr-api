import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { MedicationList } from './MedicationList';
import type { Medication } from '../../types';
import { provider } from '../../test/fixtures';

function med(id: number, overrides: Partial<Medication> = {}): Medication {
  return {
    id,
    patientId: 7,
    drugName: `Drug ${id}`,
    dose: '10',
    doseUnit: 'mg',
    route: 'Oral',
    frequency: 'Once daily',
    sig: `Take drug ${id} daily`,
    startDate: '2026-01-05',
    status: 'ACTIVE',
    isPrn: false,
    prescribedAt: '2026-01-05T09:00:00',
    ...overrides,
  };
}

describe('MedicationList', () => {
  it('compact view shows first five active meds and overflow count', () => {
    const meds = [1, 2, 3, 4, 5, 6].map((id) => med(id, { isPrn: id === 1 }));
    render(<MedicationList medications={[...meds, med(9, { status: 'DISCONTINUED' })]} compact />);

    expect(screen.getByText('6')).toBeInTheDocument();
    expect(screen.getByText('Drug 5')).toBeInTheDocument();
    expect(screen.queryByText('Drug 6')).not.toBeInTheDocument();
    expect(screen.getByText('+1 more')).toBeInTheDocument();
    expect(screen.getByText('PRN')).toBeInTheDocument();
  });

  it('compact view shows empty message', () => {
    render(<MedicationList medications={[]} compact />);
    expect(screen.getByText('No active medications')).toBeInTheDocument();
  });

  it('separates scheduled and PRN meds and wires refill/discontinue', async () => {
    const user = userEvent.setup();
    const onRefill = vi.fn();
    const onDiscontinue = vi.fn();
    render(
      <MedicationList
        medications={[
          med(1, { prescribedBy: provider, refills: 2, indication: 'Hypertension' }),
          med(2, { isPrn: true }),
          med(3, { status: 'DISCONTINUED' }),
        ]}
        onRefill={onRefill}
        onDiscontinue={onDiscontinue}
      />
    );

    expect(screen.getByText('Active (2)')).toBeInTheDocument();
    expect(screen.getByText('Scheduled Medications')).toBeInTheDocument();
    expect(screen.getByText('PRN Medications')).toBeInTheDocument();
    expect(screen.getByText('Prescribed by: Dr. Provider')).toBeInTheDocument();
    expect(screen.getByText('Refills: 2')).toBeInTheDocument();
    expect(screen.getByText('For: Hypertension')).toBeInTheDocument();
    expect(screen.getAllByText('Started: 01/05/2026')).toHaveLength(2);
    expect(screen.queryByText('Drug 3')).not.toBeInTheDocument();

    await user.click(screen.getAllByTitle('Refill')[0]);
    expect(onRefill).toHaveBeenCalledWith(1);
    await user.click(screen.getAllByTitle('Discontinue')[1]);
    expect(onDiscontinue).toHaveBeenCalledWith(2, '');
  });

  it('filters discontinued and all medications', async () => {
    const user = userEvent.setup();
    render(<MedicationList medications={[med(1), med(3, { status: 'DISCONTINUED' })]} onRefill={vi.fn()} />);

    await user.click(screen.getByRole('button', { name: 'Discontinued' }));
    expect(screen.getByText('Drug 3')).toBeInTheDocument();
    expect(screen.queryByText('Drug 1')).not.toBeInTheDocument();
    expect(screen.queryByTitle('Refill')).not.toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'All' }));
    expect(screen.getByText('Drug 1')).toBeInTheDocument();
    expect(screen.getByText('Drug 3')).toBeInTheDocument();
  });

  it('shows empty state and opens new prescription modal', async () => {
    const user = userEvent.setup();
    render(<MedicationList medications={[]} onAdd={vi.fn()} />);

    expect(screen.getByText('No medications found')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /New Rx/ }));
    expect(screen.getByText('New Prescription')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(screen.queryByText('New Prescription')).not.toBeInTheDocument();
  });
});
