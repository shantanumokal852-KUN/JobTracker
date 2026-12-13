import { expect, test } from '@playwright/test';

test.describe.serial('JobTracker critical user journeys', () => {
  const uniqueEmail = `e2e.${Date.now()}@example.com`;
  const password = 'PlaywrightPass!2026';

  test('register, persist session across reload via HttpOnly refresh cookie, log out, and sign back in', async ({
    page,
  }) => {
    await page.goto('/register');
    await page.getByLabel('Full name').fill('E2E Candidate');
    await page.getByLabel('Email address').fill(uniqueEmail);
    await page.getByLabel('Password').fill(password);
    await page.getByRole('button', { name: 'Create account' }).click();

    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();

    // Reload relies on HttpOnly refresh cookie + /auth/refresh rather than localStorage JWTs
    await page.reload();
    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.getByRole('heading', { name: 'Dashboard' })).toBeVisible();

    await page.getByRole('button', { name: 'Log out' }).click();
    await expect(page).toHaveURL(/\/login$/);

    // Verify ProtectedRoute blocks unauthenticated access and returns after login
    await page.goto('/applications');
    await expect(page).toHaveURL(/\/login$/);

    await page.getByLabel('Email address').fill(uniqueEmail);
    await page.getByLabel('Password').fill(password);
    await page.getByRole('button', { name: 'Sign in' }).click();

    await expect(page).toHaveURL(/\/applications$/);
    await expect(page.getByRole('heading', { name: 'Applications' })).toBeVisible();
  });

  test('create application, filter by URL, schedule interview & follow-up, inspect dashboard/analytics, and delete', async ({
    page,
  }) => {
    await page.goto('/login');
    await page.getByLabel('Email address').fill(uniqueEmail);
    await page.getByLabel('Password').fill(password);
    await page.getByRole('button', { name: 'Sign in' }).click();
    await expect(page).toHaveURL(/\/dashboard$/);

    // Create job application
    await page.goto('/applications/new');
    await page.getByLabel(/Company name/).fill('Stripe E2E');
    await page.getByLabel(/Job title/).fill('Backend Engineer');
    await page.getByLabel(/Job posting URL/).fill('https://stripe.com/jobs/backend-e2e');
    await page.getByRole('button', { name: 'Save application' }).click();

    await expect(page).toHaveURL(/\/applications\/\d+$/);
    await expect(page.getByText('Application added successfully.')).toBeVisible();

    // Return to list, update status inline, and verify URL query param persistence
    await page.goto('/applications');
    await page
      .getByLabel('Change status for Stripe E2E Backend Engineer')
      .selectOption('INTERVIEW');
    await expect(page.getByText('Updated Stripe E2E status to Interview.')).toBeVisible();

    await page.getByLabel('Filter by status').selectOption('INTERVIEW');
    await expect(page).toHaveURL(/status=INTERVIEW/);

    // Schedule interview
    await page.goto('/interviews');
    await page.getByRole('button', { name: 'Schedule interview' }).click();
    const interviewDialog = page.getByRole('dialog');
    await interviewDialog.getByLabel('Interviewer name').fill('Morgan Chen');
    await interviewDialog.getByRole('button', { name: 'Schedule interview' }).click();
    await expect(page.getByText('Interview scheduled successfully.')).toBeVisible();

    // Schedule and complete follow-up
    await page.goto('/follow-ups');
    await page.getByRole('button', { name: 'Add follow-up' }).click();
    const followUpDialog = page.getByRole('dialog');
    await followUpDialog.getByLabel('Notes').fill('Send post-interview thank you note');
    await followUpDialog.getByRole('button', { name: 'Schedule follow-up' }).click();
    await expect(page.getByText('Follow-up scheduled.')).toBeVisible();

    await page.getByRole('button', { name: 'Mark completed' }).first().click();
    await expect(page.getByText('Marked follow-up for Stripe E2E as completed.')).toBeVisible();

    // Verify live metrics on Dashboard and Analytics
    await page.goto('/dashboard');
    await expect(page.getByText('Total Applications')).toBeVisible();

    await page.goto('/analytics');
    await expect(page.getByRole('heading', { name: 'Analytics' })).toBeVisible();
    await expect(page.getByText('100.0%')).toBeVisible();

    // Clean up created application
    await page.goto('/applications');
    await page.getByTitle('Delete application').first().click();
    await page.getByRole('dialog').getByRole('button', { name: 'Delete' }).click();
    await expect(page.getByText('Deleted application for Stripe E2E.')).toBeVisible();
  });
});
