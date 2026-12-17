import { act, fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { NoteEditor } from './NoteEditor';
import type { ClinicalNote } from '../../types';
import { makePatient, provider } from '../../test/fixtures';

const signedNote: ClinicalNote = {
  id: 33,
  patientId: 7,
  noteType: 'H_AND_P',
  status: 'SIGNED',
  title: 'H&P',
  chiefComplaint: 'Annual exam',
  subjective: 'Feels well',
  author: provider,
  createdAt: '2026-01-01T00:00:00',
};

describe('NoteEditor', () => {
  afterEach(() => {
    vi.useRealTimers();
  });

  it('starts a new progress note and saves a draft with entered fields', async () => {
    const user = userEvent.setup();
    const onSave = vi.fn();
    const onSign = vi.fn();
    render(<NoteEditor patient={makePatient()} onSave={onSave} onSign={onSign} />);

    expect(screen.getByText('New Note')).toBeInTheDocument();
    expect(screen.getByDisplayValue('Progress Note')).toBeInTheDocument();

    await user.type(screen.getByPlaceholderText('Reason for visit...'), 'Cough');
    await user.selectOptions(screen.getByDisplayValue('Progress Note'), 'CONSULTATION');
    await user.click(screen.getByRole('button', { name: /Save Draft/ }));

    expect(onSave).toHaveBeenCalledWith(expect.objectContaining({
      noteType: 'CONSULTATION',
      chiefComplaint: 'Cough',
      status: 'DRAFT',
    }));
    expect(screen.getByText(/Auto-saved/)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Sign Note/ }));
    expect(onSign).not.toHaveBeenCalled();
  });

  it('loads an existing note and signs it', async () => {
    const user = userEvent.setup();
    const onSign = vi.fn();
    render(<NoteEditor patient={makePatient()} note={signedNote} onSign={onSign} />);

    expect(screen.getByText('Edit Note')).toBeInTheDocument();
    expect(screen.getByText('SIGNED')).toBeInTheDocument();
    expect(screen.getByDisplayValue('Annual exam')).toBeInTheDocument();
    expect(screen.getByDisplayValue('Feels well')).toBeInTheDocument();
    expect(screen.getByDisplayValue('History & Physical')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Sign Note/ }));
    expect(onSign).toHaveBeenCalledWith(33);
  });

  it('expands SmartText shortcuts in note sections', () => {
    render(<NoteEditor patient={makePatient()} />);

    const objective = screen.getByPlaceholderText(/Physical examination findings/);
    fireEvent.change(objective, { target: { value: 'Exam: .normalexam' } });
    expect((objective as HTMLTextAreaElement).value).toMatch(/^Exam: General: Alert, oriented/);

    const subjective = screen.getByPlaceholderText(/History of present illness/);
    fireEvent.change(subjective, { target: { value: '.htnfu' } });
    expect((subjective as HTMLTextAreaElement).value).toMatch(/^Patient presents for hypertension follow-up/);

    const plan = screen.getByPlaceholderText(/Problem #1:/);
    fireEvent.change(plan, { target: { value: 'Continue meds' } });
    expect(plan).toHaveValue('Continue meds');
  });

  it('applies a template from the templates modal', async () => {
    const user = userEvent.setup();
    render(<NoteEditor patient={makePatient()} />);

    await user.click(screen.getByRole('button', { name: /Templates/ }));
    expect(screen.getByText('Note Templates')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Telephone Encounter/ }));

    expect(screen.queryByText('Note Templates')).not.toBeInTheDocument();
    expect(screen.getByDisplayValue('Telephone Encounter')).toBeInTheDocument();
  });

  it('autosaves dirty notes every 30 seconds', () => {
    vi.useFakeTimers();
    const onSave = vi.fn();
    render(<NoteEditor patient={makePatient()} onSave={onSave} />);

    fireEvent.change(screen.getByPlaceholderText(/Problem #1 - ICD-10/), { target: { value: 'Stable' } });
    act(() => {
      vi.advanceTimersByTime(30000);
    });

    expect(onSave).toHaveBeenCalledTimes(1);
    expect(onSave).toHaveBeenCalledWith(expect.objectContaining({ assessment: 'Stable' }));

    act(() => {
      vi.advanceTimersByTime(30000);
    });
    expect(onSave).toHaveBeenCalledTimes(1);
  });
});
