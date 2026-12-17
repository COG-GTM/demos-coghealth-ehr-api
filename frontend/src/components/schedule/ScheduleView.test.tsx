import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { describe, expect, it, vi } from 'vitest';
import { ScheduleView } from './ScheduleView';
import type { Appointment } from '../../types';
import { makePatient, provider } from '../../test/fixtures';

const selectedDate = new Date(2026, 2, 11);

const appointment: Appointment = {
  id: 1,
  patient: makePatient(),
  provider,
  encounterType: 'FOLLOW_UP',
  status: 'CHECKED_IN',
  scheduledTime: '2026-03-11T09:00:00',
  duration: 30,
  room: 'Exam 2',
  chiefComplaint: 'Blood pressure check',
};

function renderSchedule(view: 'day' | 'week', appointments: Appointment[] = [appointment]) {
  const onDateChange = vi.fn();
  const onViewChange = vi.fn();
  render(
    <MemoryRouter>
      <ScheduleView
        appointments={appointments}
        selectedDate={selectedDate}
        onDateChange={onDateChange}
        view={view}
        onViewChange={onViewChange}
      />
    </MemoryRouter>
  );
  return { onDateChange, onViewChange };
}

describe('ScheduleView', () => {
  it('day view shows hourly slots with appointments placed by hour', () => {
    renderSchedule('day');

    expect(screen.getByText('Wednesday, March 11, 2026')).toBeInTheDocument();
    expect(screen.getByText('7:00 AM')).toBeInTheDocument();
    expect(screen.getByText('6:00 PM')).toBeInTheDocument();
    expect(screen.getAllByText('Available')).toHaveLength(11);
    expect(screen.getByText('Sample, Ana')).toBeInTheDocument();
    expect(screen.getByText('Checked In')).toBeInTheDocument();
    expect(screen.getByText('Exam 2')).toBeInTheDocument();
    expect(screen.getByText('CC: Blood pressure check')).toBeInTheDocument();
  });

  it('navigates by day in day view', async () => {
    const user = userEvent.setup();
    const { onDateChange, onViewChange } = renderSchedule('day', []);
    const [prev, next] = screen.getAllByRole('button').slice(1, 3);

    await user.click(prev);
    expect(onDateChange).toHaveBeenLastCalledWith(new Date(2026, 2, 10));
    await user.click(next);
    expect(onDateChange).toHaveBeenLastCalledWith(new Date(2026, 2, 12));
    await user.click(screen.getByRole('button', { name: 'Today' }));
    expect(onDateChange).toHaveBeenCalledTimes(3);
    await user.click(screen.getByRole('button', { name: 'Week' }));
    expect(onViewChange).toHaveBeenCalledWith('week');
  });

  it('week view groups appointments by day and navigates by week', async () => {
    const user = userEvent.setup();
    const { onDateChange, onViewChange } = renderSchedule('week');

    expect(screen.getByText('Week of March 11, 2026')).toBeInTheDocument();
    for (const day of ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']) {
      expect(screen.getByText(day)).toBeInTheDocument();
    }
    expect(screen.getByText('Sample, Ana')).toBeInTheDocument();
    expect(screen.queryByText('Available')).not.toBeInTheDocument();

    const [prev, next] = screen.getAllByRole('button').slice(1, 3);
    await user.click(prev);
    expect(onDateChange).toHaveBeenLastCalledWith(new Date(2026, 2, 4));
    await user.click(next);
    expect(onDateChange).toHaveBeenLastCalledWith(new Date(2026, 2, 18));
    await user.click(screen.getByRole('button', { name: 'Day' }));
    expect(onViewChange).toHaveBeenCalledWith('day');
  });
});
