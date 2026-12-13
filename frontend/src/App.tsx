import { Suspense, lazy } from 'react';
import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { AppLayout } from './components/AppLayout';
import { ErrorBoundary } from './components/ErrorBoundary';
import { ProtectedRoute } from './components/ProtectedRoute';
import { PublicOnlyRoute } from './components/PublicOnlyRoute';
import { LoadingSpinner } from './components/ui/LoadingSpinner';
import { AuthProvider } from './context/AuthContext';
import { ThemeProvider } from './context/ThemeContext';
import { LandingPage } from './pages/LandingPage';
import { LoginPage } from './pages/LoginPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { RegisterPage } from './pages/RegisterPage';

const DashboardPage = lazy(() =>
  import('./pages/DashboardPage').then((m) => ({ default: m.DashboardPage }))
);
const ApplicationsPage = lazy(() =>
  import('./pages/ApplicationsPage').then((m) => ({ default: m.ApplicationsPage }))
);
const AddApplicationPage = lazy(() =>
  import('./pages/AddApplicationPage').then((m) => ({ default: m.AddApplicationPage }))
);
const ApplicationDetailsPage = lazy(() =>
  import('./pages/ApplicationDetailsPage').then((m) => ({ default: m.ApplicationDetailsPage }))
);
const EditApplicationPage = lazy(() =>
  import('./pages/EditApplicationPage').then((m) => ({ default: m.EditApplicationPage }))
);
const InterviewsPage = lazy(() =>
  import('./pages/InterviewsPage').then((m) => ({ default: m.InterviewsPage }))
);
const AnalyticsPage = lazy(() =>
  import('./pages/AnalyticsPage').then((m) => ({ default: m.AnalyticsPage }))
);
const GoalsPage = lazy(() =>
  import('./pages/GoalsPage').then((m) => ({ default: m.GoalsPage }))
);
const FollowUpsPage = lazy(() =>
  import('./pages/FollowUpsPage').then((m) => ({ default: m.FollowUpsPage }))
);
const SettingsPage = lazy(() =>
  import('./pages/SettingsPage').then((m) => ({ default: m.SettingsPage }))
);

export function App() {
  return (
    <ThemeProvider>
      <ErrorBoundary>
        <AuthProvider>
          <BrowserRouter>
            <ErrorBoundary>
              <Suspense fallback={<LoadingSpinner fullScreen label="Loading page..." />}>
                <Routes>
                  <Route path="/" element={<LandingPage />} />

                  <Route element={<PublicOnlyRoute />}>
                    <Route path="/login" element={<LoginPage />} />
                    <Route path="/register" element={<RegisterPage />} />
                  </Route>

                  <Route element={<ProtectedRoute />}>
                    <Route element={<AppLayout />}>
                      <Route path="/dashboard" element={<DashboardPage />} />
                      <Route path="/applications" element={<ApplicationsPage />} />
                      <Route path="/applications/new" element={<AddApplicationPage />} />
                      <Route path="/applications/:id" element={<ApplicationDetailsPage />} />
                      <Route path="/applications/:id/edit" element={<EditApplicationPage />} />
                      <Route path="/interviews" element={<InterviewsPage />} />
                      <Route path="/analytics" element={<AnalyticsPage />} />
                      <Route path="/goals" element={<GoalsPage />} />
                      <Route path="/follow-ups" element={<FollowUpsPage />} />
                      <Route path="/settings" element={<SettingsPage />} />
                    </Route>
                  </Route>

                  <Route path="*" element={<NotFoundPage />} />
                </Routes>
              </Suspense>
            </ErrorBoundary>
          </BrowserRouter>
        </AuthProvider>
      </ErrorBoundary>
    </ThemeProvider>
  );
}

export default App;
