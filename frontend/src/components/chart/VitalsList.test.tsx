import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { VitalsList } from './VitalsList';
import type { Vital } from '../../types';

const latest: Vital = {
  id: 2,
  patientId: 7,
  recordedAt: '2026-03-10T09:30:00',
  bloodPressureSystolic: 185,
  bloodPressureDiastolic: 95,
  heartRate: 55,
  temperature: 98.6,
  oxygenSaturation: 89,
  respiratoryRate: 22,
  weight: 180,
  height: 70,
  bmi: 25.8,
  painLevel: 0,
};

const older: Vital = {
  id: 1,
  patientId: 7,
  recordedAt: '2026-02-01T08:00:00',
  bloodPressureSystolic: 120,
  bloodPressureDiastolic: 80,
};

describe('VitalsList', () => {
  it('shows compact summary with status colours for the latest vitals', () => {
    render(<VitalsList vitals={[latest, older]} compact />);

    expect(screen.getByText('Recent Vitals')).toBeInTheDocument();
    expect(screen.getByText('03/10/2026')).toBeInTheDocument();
    expect(screen.getByText('185/95 mmHg')).toHaveClass('text-danger-600', 'font-bold');
    expect(screen.getByText('55 bpm')).toHaveClass('text-warning-600');
    expect(screen.getByText('98.6°F')).toHaveClass('text-success-600');
    expect(screen.getByText('89%')).toHaveClass('text-danger-600', 'font-bold');
    expect(screen.getByText('180 lbs')).toBeInTheDocument();
    expect(screen.getByText('25.8')).toBeInTheDocument();
  });

  it('shows placeholders in compact mode when values are missing', () => {
    render(<VitalsList vitals={[older]} compact />);
    expect(screen.getByText('-- bpm')).toBeInTheDocument();
    expect(screen.getByText('--°F')).toBeInTheDocument();
    expect(screen.getByText('-- lbs')).toBeInTheDocument();
  });

  it('shows empty message in compact mode without vitals', () => {
    render(<VitalsList vitals={[]} compact />);
    expect(screen.getByText('No vitals recorded')).toBeInTheDocument();
  });

  it('shows empty state with record action in full mode', async () => {
    render(<VitalsList vitals={[]} onAdd={vi.fn()} />);
    expect(screen.getByText('No vital signs have been recorded for this patient')).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: /Record Vitals/ })).toHaveLength(2);
  });

  it('renders latest vitals, history rows and trend selector', async () => {
    const user = userEvent.setup();
    render(<VitalsList vitals={[latest, older]} />);

    expect(screen.getByText('Latest Vitals - 03/10/2026 9:30 AM')).toBeInTheDocument();
    expect(screen.getByText('Blood Pressure', { selector: 'div' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Record Vitals/ })).not.toBeInTheDocument();

    const rows = screen.getAllByRole('row');
    expect(rows).toHaveLength(3);
    expect(within(rows[1]).getByText('185/95')).toHaveClass('text-danger-600');
    expect(within(rows[2]).getByText('120/80')).toHaveClass('text-success-600');
    expect(within(rows[2]).getAllByText('--').length).toBeGreaterThan(0);

    const select = screen.getByRole('combobox');
    await user.selectOptions(select, 'heartRate');
    expect(select).toHaveValue('heartRate');
  });

  it('opens and closes the record vitals modal', async () => {
    const user = userEvent.setup();
    render(<VitalsList vitals={[latest]} onAdd={vi.fn()} />);

    await user.click(screen.getByRole('button', { name: /Record Vitals/ }));
    expect(screen.getByText('Record Vital Signs')).toBeInTheDocument();
    expect(screen.getByPlaceholderText('120')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(screen.queryByText('Record Vital Signs')).not.toBeInTheDocument();
  });
});
