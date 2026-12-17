import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import { ResultsView } from './ResultsView';
import type { ImagingResult, LabPanel } from '../../types';
import { provider } from '../../test/fixtures';

const panel: LabPanel = {
  panelName: 'Basic Metabolic Panel',
  orderedAt: '2026-02-01T08:00:00',
  resultedAt: '2026-02-01T12:15:00',
  status: 'FINAL',
  results: [
    {
      id: 1, patientId: 7, testCode: 'GLU', testName: 'Glucose', value: '210', unit: 'mg/dL',
      referenceRange: '70-99', flag: 'CRITICAL_HIGH', status: 'FINAL', resultedAt: '2026-02-01T12:15:00',
    },
    {
      id: 2, patientId: 7, testCode: 'NA', testName: 'Sodium', value: '140', unit: 'mmol/L',
      flag: 'NORMAL', status: 'FINAL', resultedAt: '2026-02-01T12:15:00', reviewedAt: '2026-02-02T09:00:00',
    },
  ],
};

const imaging: ImagingResult = {
  id: 5,
  patientId: 7,
  studyType: 'XR',
  studyDescription: 'Chest X-Ray',
  bodyPart: 'Chest',
  laterality: 'Bilateral',
  status: 'PRELIMINARY',
  orderedAt: '2026-02-03T08:00:00',
  performedAt: '2026-02-03T10:00:00',
  reportedAt: '2026-02-03T11:00:00',
  impression: 'No acute findings',
  findings: 'Lungs clear',
  radiologist: provider,
};

describe('ResultsView', () => {
  it('shows lab panels with flags, review status and unreviewed counts', () => {
    render(<ResultsView labPanels={[panel]} imagingResults={[imaging]} onMarkReviewed={vi.fn()} />);

    expect(screen.getByText('Basic Metabolic Panel')).toBeInTheDocument();
    expect(screen.getByText('02/01/2026 12:15 PM')).toBeInTheDocument();
    expect(screen.getByText('210 mg/dL')).toHaveClass('text-danger-600', 'font-bold');
    expect(screen.getByText('HH')).toBeInTheDocument();
    expect(screen.getByText('70-99')).toBeInTheDocument();
    expect(screen.getByText('--')).toBeInTheDocument();
    expect(screen.getByText('Pending')).toBeInTheDocument();
    expect(screen.getByText('Reviewed')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Mark Reviewed/ })).toBeInTheDocument();
    expect(screen.getAllByText('1')).toHaveLength(2);
  });

  it('opens a trend modal for a result', async () => {
    const user = userEvent.setup();
    render(<ResultsView labPanels={[panel]} imagingResults={[]} />);

    await user.click(screen.getAllByTitle('View Trend')[0]);
    expect(screen.getByText('Glucose Trend')).toBeInTheDocument();
    expect(screen.getByText('Reference Range: 70-99')).toBeInTheDocument();

    await user.keyboard('{Escape}');
    expect(screen.queryByText('Glucose Trend')).not.toBeInTheDocument();

    await user.click(screen.getAllByTitle('View Trend')[1]);
    expect(screen.getByText('Reference Range: Not specified')).toBeInTheDocument();
  });

  it('shows imaging details and marks imaging reviewed', async () => {
    const user = userEvent.setup();
    const onMarkReviewed = vi.fn();
    render(<ResultsView labPanels={[]} imagingResults={[imaging]} onMarkReviewed={onMarkReviewed} />);

    expect(screen.getByText('No lab results')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Imaging/ }));

    expect(screen.getByText('Chest X-Ray')).toBeInTheDocument();
    expect(screen.getByText('Chest (Bilateral)')).toBeInTheDocument();
    expect(screen.getByText('No acute findings')).toBeInTheDocument();
    expect(screen.getByText('Lungs clear')).toBeInTheDocument();
    expect(screen.getByText('Radiologist: Dr. Provider')).toBeInTheDocument();
    expect(screen.getByText('Reported: 02/03/2026 11:00 AM')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Mark Reviewed/ }));
    expect(onMarkReviewed).toHaveBeenCalledWith('imaging', 5);
  });

  it('shows imaging empty state', async () => {
    const user = userEvent.setup();
    render(<ResultsView labPanels={[]} imagingResults={[]} />);
    await user.click(screen.getByRole('button', { name: /Imaging/ }));
    expect(screen.getByText('No imaging studies on file for this patient')).toBeInTheDocument();
  });
});
