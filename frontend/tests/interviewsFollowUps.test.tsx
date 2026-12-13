import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { useState } from 'react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ApplicationSelect } from '../src/components/applications/ApplicationSelect';
import { FollowUpsPage } from '../src/pages/FollowUpsPage';
import { InterviewsPage } from '../src/pages/InterviewsPage';
import { applicationService } from '../src/services/applicationService';
import { followUpService } from '../src/services/followUpService';
import { interviewService } from '../src/services/interviewService';
import type { JobApplication, PagedResponse } from '../src/types/application';
import type { FollowUp } from '../src/types/followUp';
import type { Interview } from '../src/types/interview';

function makeApp(id: number, companyName = `Company ${id}`): JobApplication {
  return {
    id,
    companyName,
    jobTitle: `Software Engineer ${id}`,
    jobDescription: null,
    location: 'Remote',
    jobType: 'FULL_TIME',
    workMode: 'REMOTE',
    salaryRange: null,
    jobUrl: null,
    applicationDate: '2026-03-01',
    status: 'INTERVIEW',
    source: 'Referral',
    notes: null,
    createdAt: '2026-03-01T10:00:00Z',
    updatedAt: '2026-03-01T10:00:00Z',
  };
}

function makeInterview(overrides: Partial<Interview> = {}): Interview {
  return {
    id: 10,
    applicationId: 1,
    companyName: 'Acme Corp',
    jobTitle: 'Backend Engineer',
    interviewDate: '2099-05-01T14:00:00',
    interviewType: 'TECHNICAL',
    interviewRound: 1,
    interviewerName: 'Jordan Smith',
    meetingLink: 'https://meet.example.com/123',
    notes: 'System design prep',
    outcome: 'PENDING',
    createdAt: '2026-03-01T10:00:00Z',
    updatedAt: '2026-03-01T10:00:00Z',
    ...overrides,
  };
}

function makeFollowUp(overrides: Partial<FollowUp> = {}): FollowUp {
  return {
    id: 20,
    applicationId: 1,
    companyName: 'Acme Corp',
    jobTitle: 'Backend Engineer',
    followUpDate: '2026-03-01',
    notes: 'Check recruiter status',
    completed: false,
    overdue: true,
    completedAt: null,
    createdAt: '2026-02-25T10:00:00Z',
    updatedAt: '2026-02-25T10:00:00Z',
    ...overrides,
  };
}

describe('interviews, follow-ups, and paginated application selector workflows', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('filters interviews, creates a new interview, and updates outcome on InterviewsPage', async () => {
    const apps = [makeApp(1, 'Acme Corp')];
    const pagedApps: PagedResponse<JobApplication> = {
      content: apps,
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    };

    const existing = makeInterview({ id: 10 });
    const created = makeInterview({ id: 11, interviewRound: 2, interviewerName: 'Taylor' });

    const listInterviewsSpy = vi
      .spyOn(interviewService, 'list')
      .mockResolvedValueOnce([existing])
      .mockResolvedValueOnce([])
      .mockResolvedValueOnce([existing, created])
      .mockResolvedValueOnce([existing, created]);

    vi.spyOn(applicationService, 'list').mockResolvedValue(pagedApps);
    const createSpy = vi.spyOn(interviewService, 'create').mockResolvedValueOnce(created);
    const updateSpy = vi
      .spyOn(interviewService, 'updateOutcome')
      .mockResolvedValueOnce({ ...existing, outcome: 'PASSED' });

    render(
      <MemoryRouter initialEntries={['/interviews']}>
        <Routes>
          <Route path="/interviews" element={<InterviewsPage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByText('Acme Corp')).toBeInTheDocument();
    expect(listInterviewsSpy).toHaveBeenCalledWith({ filter: 'upcoming' });

    // Switch filter tab to Completed & Past
    fireEvent.click(screen.getByRole('button', { name: 'Completed & Past' }));
    expect(await screen.findByText('No completed or past interviews')).toBeInTheDocument();
    expect(listInterviewsSpy).toHaveBeenCalledWith({ filter: 'completed' });

    // Switch back to Upcoming and create a new interview via modal
    fireEvent.click(screen.getByRole('button', { name: 'Upcoming' }));
    expect((await screen.findAllByText('Acme Corp')).length).toBeGreaterThan(0);

    fireEvent.click(screen.getByRole('button', { name: 'Schedule interview' }));
    expect(await screen.findByRole('heading', { name: 'Schedule interview' })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Interviewer name'), {
      target: { value: 'Taylor' },
    });
    const scheduleButtons = screen.getAllByRole('button', { name: 'Schedule interview' });
    fireEvent.click(scheduleButtons[scheduleButtons.length - 1]);

    await waitFor(() => {
      expect(createSpy).toHaveBeenCalledTimes(1);
    });
    expect(await screen.findByText('Interview scheduled successfully.')).toBeInTheDocument();

    // Update interview outcome inline
    const outcomeSelect = screen.getByLabelText('Outcome for Round 1 at Acme Corp');
    fireEvent.change(outcomeSelect, { target: { value: 'PASSED' } });

    await waitFor(() => {
      expect(updateSpy).toHaveBeenCalledWith(10, 'PASSED');
    });
    expect(await screen.findByText('Marked Round 1 at Acme Corp as Passed.')).toBeInTheDocument();
  });

  it('shows overdue banner, filters tabs, creates, and completes follow-ups on FollowUpsPage', async () => {
    const apps = [makeApp(1, 'Acme Corp')];
    const pagedApps: PagedResponse<JobApplication> = {
      content: apps,
      page: 0,
      size: 100,
      totalElements: 1,
      totalPages: 1,
      first: true,
      last: true,
    };

    const overdueFollowUp = makeFollowUp({ id: 20, overdue: true, completed: false });
    const completedFollowUp = makeFollowUp({
      id: 20,
      overdue: false,
      completed: true,
      completedAt: '2026-03-05T12:00:00Z',
    });

    const listFollowUpsSpy = vi
      .spyOn(followUpService, 'list')
      .mockResolvedValueOnce([overdueFollowUp])
      .mockResolvedValueOnce([completedFollowUp])
      .mockResolvedValueOnce([overdueFollowUp, makeFollowUp({ id: 21, overdue: false })]);

    vi.spyOn(applicationService, 'list').mockResolvedValue(pagedApps);
    const completeSpy = vi
      .spyOn(followUpService, 'updateCompletion')
      .mockResolvedValueOnce(completedFollowUp);
    const createSpy = vi
      .spyOn(followUpService, 'create')
      .mockResolvedValueOnce(makeFollowUp({ id: 21, overdue: false, notes: 'Send thank-you note' }));

    render(
      <MemoryRouter initialEntries={['/follow-ups']}>
        <Routes>
          <Route path="/follow-ups" element={<FollowUpsPage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByText(/overdue/)).toBeInTheDocument();
    expect(screen.getByText('Check recruiter status')).toBeInTheDocument();

    // Mark follow-up completed
    fireEvent.click(screen.getByRole('button', { name: 'Mark completed' }));

    await waitFor(() => {
      expect(completeSpy).toHaveBeenCalledWith(20, true);
    });
    expect(await screen.findByText('Marked follow-up for Acme Corp as completed.')).toBeInTheDocument();

    // Switch tab to Completed
    fireEvent.click(screen.getByRole('button', { name: 'Completed' }));
    await waitFor(() => {
      expect(listFollowUpsSpy).toHaveBeenCalledWith({ filter: 'completed' });
    });

    // Add new follow-up via modal
    fireEvent.click(screen.getByRole('button', { name: 'Add follow-up' }));
    expect(await screen.findByRole('heading', { name: 'Schedule follow-up' })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Notes'), {
      target: { value: 'Send thank-you note' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Schedule follow-up' }));

    await waitFor(() => {
      expect(createSpy).toHaveBeenCalledTimes(1);
    });
    expect(await screen.findByText('Follow-up scheduled.')).toBeInTheDocument();
  });

  it('loads applications beyond 100 and searches via server API in ApplicationSelect', async () => {
    const initialHundred = Array.from({ length: 100 }, (_, i) => makeApp(i + 1, `Firm ${i + 1}`));
    const pageOneExtra = [
      makeApp(100, 'Firm 100'),
      makeApp(101, 'DeepMind Labs'),
      makeApp(102, 'OpenAI'),
    ];

    const listSpy = vi
      .spyOn(applicationService, 'list')
      .mockResolvedValueOnce({
        content: [makeApp(101, 'DeepMind Labs')],
        page: 0,
        size: 50,
        totalElements: 1,
        totalPages: 1,
        first: true,
        last: true,
      })
      .mockResolvedValueOnce({
        content: pageOneExtra,
        page: 1,
        size: 100,
        totalElements: 102,
        totalPages: 2,
        first: false,
        last: true,
      });

    function Wrapper() {
      const [selected, setSelected] = useState('1');
      return (
        <ApplicationSelect
          id="app-select"
          value={selected}
          onChange={setSelected}
          initialApplications={initialHundred}
          totalApplications={102}
        />
      );
    }

    render(<Wrapper />);

    expect(screen.getByText('Showing 100 of 102 applications')).toBeInTheDocument();

    // Server-side search triggers when not all records are loaded yet
    fireEvent.change(screen.getByLabelText('Search job applications'), {
      target: { value: 'DeepMind' },
    });

    await waitFor(() => {
      expect(listSpy).toHaveBeenCalledWith({
        search: 'DeepMind',
        page: 0,
        size: 50,
        sortDir: 'desc',
      });
    });
    expect(await screen.findByText('DeepMind Labs — Software Engineer 101')).toBeInTheDocument();

    // Clear search and load additional page beyond 100
    fireEvent.click(screen.getByLabelText('Clear application search'));
    fireEvent.click(screen.getByRole('button', { name: 'Load more' }));

    expect(await screen.findByText('OpenAI — Software Engineer 102')).toBeInTheDocument();
    expect(screen.getByText('Showing 102 of 102 applications')).toBeInTheDocument();
    expect(listSpy).toHaveBeenCalledWith({ page: 1, size: 100, sortDir: 'desc' });
  });
});
