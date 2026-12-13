import { fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AddApplicationPage } from '../src/pages/AddApplicationPage';
import { ApplicationsPage } from '../src/pages/ApplicationsPage';
import { EditApplicationPage } from '../src/pages/EditApplicationPage';
import { applicationService } from '../src/services/applicationService';
import type { JobApplication, PagedResponse } from '../src/types/application';

function makeApplication(overrides: Partial<JobApplication> = {}): JobApplication {
  return {
    id: 1,
    companyName: 'Acme Corp',
    jobTitle: 'Backend Engineer',
    jobDescription: 'Spring Boot services',
    location: 'Remote',
    jobType: 'FULL_TIME',
    workMode: 'REMOTE',
    salaryRange: '$120k',
    jobUrl: 'https://acme.example.com/jobs/1',
    applicationDate: '2026-03-01',
    status: 'APPLIED',
    source: 'LinkedIn',
    notes: 'Applied directly',
    createdAt: '2026-03-01T10:00:00Z',
    updatedAt: '2026-03-01T10:00:00Z',
    ...overrides,
  };
}

function LocationSearchObserver() {
  const location = useLocation();
  return <div data-testid="location-observer">{`${location.pathname}${location.search}`}</div>;
}

describe('application management workflows', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
  });

  it('loads URL filters, renders readable status updates, handles pagination, and deletes an application', async () => {
    const appOne = makeApplication({ id: 1, companyName: 'Stripe', status: 'INTERVIEW' });
    const appTwo = makeApplication({ id: 2, companyName: 'Stripe Labs', jobTitle: 'Platform Eng', status: 'INTERVIEW' });

    const pageZero: PagedResponse<JobApplication> = {
      content: [appOne],
      page: 0,
      size: 10,
      totalElements: 12,
      totalPages: 2,
      first: true,
      last: false,
    };
    const pageOne: PagedResponse<JobApplication> = {
      content: [appTwo],
      page: 1,
      size: 10,
      totalElements: 12,
      totalPages: 2,
      first: false,
      last: true,
    };

    const listSpy = vi
      .spyOn(applicationService, 'list')
      .mockResolvedValueOnce(pageZero)
      .mockResolvedValueOnce(pageOne)
      .mockResolvedValueOnce(pageZero);

    const updateStatusSpy = vi
      .spyOn(applicationService, 'updateStatus')
      .mockResolvedValueOnce({ ...appOne, status: 'ASSESSMENT' });

    const removeSpy = vi.spyOn(applicationService, 'remove').mockResolvedValueOnce();

    render(
      <MemoryRouter initialEntries={['/applications?search=Stripe&status=INTERVIEW&sortDir=asc']}>
        <LocationSearchObserver />
        <Routes>
          <Route path="/applications" element={<ApplicationsPage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(screen.getByText('Loading applications...')).toBeInTheDocument();
    expect((await screen.findAllByText('Backend Engineer')).length).toBeGreaterThan(0);

    expect(listSpy).toHaveBeenCalledWith({
      search: 'Stripe',
      status: 'INTERVIEW',
      sortDir: 'asc',
      page: 0,
      size: 10,
    });

    // Inline status update formats readable label ("Assessment") instead of raw enum
    const statusSelect = screen.getAllByLabelText('Change status for Stripe Backend Engineer')[0];
    fireEvent.change(statusSelect, { target: { value: 'ASSESSMENT' } });

    await waitFor(() => {
      expect(updateStatusSpy).toHaveBeenCalledWith(1, 'ASSESSMENT');
    });
    expect(await screen.findByText('Updated Stripe status to Assessment.')).toBeInTheDocument();

    // Next page updates URL query string and loads page 1
    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    expect((await screen.findAllByText('Platform Eng')).length).toBeGreaterThan(0);
    expect(screen.getByTestId('location-observer')).toHaveTextContent(
      '/applications?search=Stripe&status=INTERVIEW&sortDir=asc&page=1'
    );

    // Delete last item on page 1 decrements page back to 0 and shows deletion toast
    fireEvent.click(screen.getAllByTitle('Delete application')[0]);
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByRole('heading', { name: 'Delete application' })).toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole('button', { name: 'Delete' }));

    await waitFor(() => {
      expect(removeSpy).toHaveBeenCalledWith(2);
    });
    expect(await screen.findByText('Deleted application for Stripe Labs.')).toBeInTheDocument();
    await waitFor(() => {
      expect(screen.getByTestId('location-observer')).toHaveTextContent(
        '/applications?search=Stripe&status=INTERVIEW&sortDir=asc'
      );
    });
  });

  it('displays empty filtered state with clear filters button', async () => {
    vi.spyOn(applicationService, 'list').mockResolvedValueOnce({
      content: [],
      page: 0,
      size: 10,
      totalElements: 0,
      totalPages: 0,
      first: true,
      last: true,
    });

    render(
      <MemoryRouter initialEntries={['/applications?status=OFFER']}>
        <Routes>
          <Route path="/applications" element={<ApplicationsPage />} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByText('No matching applications')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Clear filters' })).toBeInTheDocument();
  });

  it('blocks unsafe javascript: URLs on AddApplicationPage and submits valid applications', async () => {
    const createSpy = vi
      .spyOn(applicationService, 'create')
      .mockResolvedValueOnce(makeApplication({ id: 42, companyName: 'Linear', jobTitle: 'Fullstack Engineer' }));

    render(
      <MemoryRouter initialEntries={['/applications/new']}>
        <Routes>
          <Route path="/applications/new" element={<AddApplicationPage />} />
          <Route path="/applications/:id" element={<div>Details Route Reached</div>} />
        </Routes>
      </MemoryRouter>
    );

    fireEvent.change(screen.getByLabelText(/Company name/), { target: { value: 'Linear' } });
    fireEvent.change(screen.getByLabelText(/Job title/), { target: { value: 'Fullstack Engineer' } });
    fireEvent.change(screen.getByLabelText(/Job posting URL/), {
      target: { value: 'javascript:alert(1)' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save application' }));

    expect(await screen.findByText('Please enter a valid http:// or https:// URL')).toBeInTheDocument();
    expect(createSpy).not.toHaveBeenCalled();

    fireEvent.change(screen.getByLabelText(/Job posting URL/), {
      target: { value: 'https://linear.app/careers' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save application' }));

    await waitFor(() => {
      expect(createSpy).toHaveBeenCalledTimes(1);
    });
    expect(await screen.findByText('Details Route Reached')).toBeInTheDocument();
  });

  it('loads and updates an existing application on EditApplicationPage', async () => {
    const existing = makeApplication({ id: 7, companyName: 'Vercel', jobTitle: 'Frontend Eng' });
    vi.spyOn(applicationService, 'getById').mockResolvedValueOnce(existing);
    const updateSpy = vi.spyOn(applicationService, 'update').mockResolvedValueOnce({
      ...existing,
      jobTitle: 'Senior Frontend Eng',
    });

    render(
      <MemoryRouter initialEntries={['/applications/7/edit']}>
        <Routes>
          <Route path="/applications/:id/edit" element={<EditApplicationPage />} />
          <Route path="/applications/:id" element={<div>Updated Details View</div>} />
        </Routes>
      </MemoryRouter>
    );

    expect(await screen.findByDisplayValue('Vercel')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText(/Job title/), {
      target: { value: 'Senior Frontend Eng' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Save changes' }));

    await waitFor(() => {
      expect(updateSpy).toHaveBeenCalledWith(
        '7',
        expect.objectContaining({
          companyName: 'Vercel',
          jobTitle: 'Senior Frontend Eng',
        })
      );
    });
    expect(await screen.findByText('Updated Details View')).toBeInTheDocument();
  });
});
