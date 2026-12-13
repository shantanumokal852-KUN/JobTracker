import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ProtectedRoute } from '../src/components/ProtectedRoute';
import { PublicOnlyRoute } from '../src/components/PublicOnlyRoute';
import { AuthProvider } from '../src/context/AuthContext';
import { LoginPage } from '../src/pages/LoginPage';
import { RegisterPage } from '../src/pages/RegisterPage';
import { tokenStorage } from '../src/services/api';
import { authService } from '../src/services/authService';
import type { AuthResponse, User } from '../src/types/auth';

const TEST_USER: User = {
  id: 1,
  fullName: 'Alice Developer',
  email: 'alice@example.com',
  role: 'USER',
  createdAt: '2026-01-10T09:00:00Z',
};

const TEST_AUTH_RESPONSE: AuthResponse = {
  accessToken: 'jwt-access-token',
  tokenType: 'Bearer',
  expiresInSeconds: 900,
  user: TEST_USER,
};

function renderAuthRouter(initialEntries: string[]) {
  return render(
    <AuthProvider>
      <MemoryRouter initialEntries={initialEntries}>
        <Routes>
          <Route element={<PublicOnlyRoute />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/register" element={<RegisterPage />} />
          </Route>
          <Route element={<ProtectedRoute />}>
            <Route path="/dashboard" element={<div>Protected Dashboard View</div>} />
          </Route>
        </Routes>
      </MemoryRouter>
    </AuthProvider>
  );
}

describe('authentication and route guard workflows', () => {
  beforeEach(() => {
    localStorage.clear();
    tokenStorage.clear();
  });

  it('redirects unauthenticated users from ProtectedRoute to login and navigates back after sign-in', async () => {
    const loginSpy = vi.spyOn(authService, 'login').mockResolvedValueOnce(TEST_AUTH_RESPONSE);

    renderAuthRouter(['/dashboard']);

    expect(await screen.findByRole('heading', { name: 'Sign in to your account' })).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Email address'), {
      target: { value: '  alice@example.com  ' },
    });
    fireEvent.change(screen.getByLabelText('Password'), {
      target: { value: 'StrongPass!2026' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Protected Dashboard View')).toBeInTheDocument();
    expect(loginSpy).toHaveBeenCalledWith({
      email: 'alice@example.com',
      password: 'StrongPass!2026',
    });
    expect(tokenStorage.getAccessToken()).toBe('jwt-access-token');
  });

  it('shows API error alert when login fails', async () => {
    vi.spyOn(authService, 'login').mockRejectedValueOnce({
      isAxiosError: true,
      response: {
        status: 401,
        data: {
          status: 401,
          error: 'Unauthorized',
          message: 'Invalid email or password',
        },
      },
    });

    renderAuthRouter(['/login']);

    fireEvent.change(screen.getByLabelText('Email address'), {
      target: { value: 'alice@example.com' },
    });
    fireEvent.change(screen.getByLabelText('Password'), {
      target: { value: 'WrongPassword1' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Invalid email or password')).toBeInTheDocument();
    expect(screen.queryByText('Protected Dashboard View')).not.toBeInTheDocument();
  });

  it('redirects authenticated users away from PublicOnlyRoute to dashboard', async () => {
    tokenStorage.setAccessToken('existing-access-token');
    vi.spyOn(authService, 'getMe').mockResolvedValueOnce(TEST_USER);

    renderAuthRouter(['/login']);

    expect(await screen.findByText('Protected Dashboard View')).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'Sign in to your account' })).not.toBeInTheDocument();
  });

  it('validates registration password policy before submitting and navigates on valid registration', async () => {
    const registerSpy = vi.spyOn(authService, 'register').mockResolvedValueOnce(TEST_AUTH_RESPONSE);

    renderAuthRouter(['/register']);

    fireEvent.change(screen.getByLabelText('Full name'), {
      target: { value: 'Alice Developer' },
    });
    fireEvent.change(screen.getByLabelText('Email address'), {
      target: { value: 'alice@example.com' },
    });

    // Too short
    fireEvent.change(screen.getByLabelText('Password'), {
      target: { value: 'Short1!' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Create account' }));

    expect(await screen.findByText('Password must be at least 10 characters long')).toBeInTheDocument();
    expect(registerSpy).not.toHaveBeenCalled();

    // Missing number or special character
    fireEvent.change(screen.getByLabelText('Password'), {
      target: { value: 'OnlyLettersPass' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Create account' }));

    expect(
      await screen.findByText('Password must include at least one letter and one number or special character')
    ).toBeInTheDocument();
    expect(registerSpy).not.toHaveBeenCalled();

    // Valid registration
    fireEvent.change(screen.getByLabelText('Password'), {
      target: { value: 'ValidPass123' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Create account' }));

    await waitFor(() => {
      expect(registerSpy).toHaveBeenCalledWith({
        fullName: 'Alice Developer',
        email: 'alice@example.com',
        password: 'ValidPass123',
      });
    });
    expect(await screen.findByText('Protected Dashboard View')).toBeInTheDocument();
  });
});
