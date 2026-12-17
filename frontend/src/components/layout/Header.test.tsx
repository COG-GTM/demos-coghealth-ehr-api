import { fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { Header } from './Header';

const navigate = vi.fn();

vi.mock('react-router-dom', async (importOriginal) => {
  const actual = await importOriginal<typeof import('react-router-dom')>();
  return { ...actual, useNavigate: () => navigate };
});

function renderHeader(onMenuClick = vi.fn()) {
  render(
    <MemoryRouter>
      <Header onMenuClick={onMenuClick} />
    </MemoryRouter>
  );
  return onMenuClick;
}

describe('Header', () => {
  beforeEach(() => {
    navigate.mockReset();
  });

  it('searches patients by navigating with an encoded query', async () => {
    const user = userEvent.setup();
    renderHeader();
    const input = screen.getByPlaceholderText('Search patients (Ctrl+K)');

    await user.type(input, 'Sample A');
    expect(screen.getByText('Press Enter to search for "Sample A"')).toBeInTheDocument();
    await user.keyboard('{Enter}');

    expect(navigate).toHaveBeenCalledWith('/patients?q=Sample%20A');
    expect(input).toHaveValue('');
  });

  it('ignores blank searches', async () => {
    const user = userEvent.setup();
    renderHeader();
    await user.type(screen.getByPlaceholderText('Search patients (Ctrl+K)'), '   {Enter}');
    expect(navigate).not.toHaveBeenCalled();
  });

  it('calls onMenuClick from the menu button', async () => {
    const user = userEvent.setup();
    const onMenuClick = renderHeader();
    await user.click(screen.getAllByRole('button')[0]);
    expect(onMenuClick).toHaveBeenCalledTimes(1);
  });

  it('toggles the inbox dropdown and closes it on outside click', async () => {
    const user = userEvent.setup();
    renderHeader();

    expect(screen.getByText('9+')).toBeInTheDocument();
    await user.click(screen.getByText('9+'));
    expect(screen.getByText('5 pending review')).toBeInTheDocument();
    expect(screen.getByText('4 unread')).toBeInTheDocument();
    expect(screen.getByText('3 pending')).toBeInTheDocument();

    fireEvent.mouseDown(document.body);
    expect(screen.queryByText('5 pending review')).not.toBeInTheDocument();

    await user.click(screen.getByText('9+'));
    await user.click(screen.getByText('Results'));
    expect(screen.queryByText('5 pending review')).not.toBeInTheDocument();
  });

  it('opens the profile menu and signs out', async () => {
    const user = userEvent.setup();
    renderHeader();

    await user.click(screen.getByText('Dr. Chen'));
    expect(screen.getByText('Internal Medicine')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: /Sign out/ }));

    expect(navigate).toHaveBeenCalledWith('/login');
    expect(screen.queryByText('Internal Medicine')).not.toBeInTheDocument();
  });
});
