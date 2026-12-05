import { BrowserRouter, Route, Routes } from 'react-router-dom';
import { AppLayout } from './components/AppLayout';
import { ProtectedRoute } from './components/ProtectedRoute';
import { PublicOnlyRoute } from './components/PublicOnlyRoute';
import { AuthProvider } from './context/AuthContext';
import { ThemeProvider } from './context/ThemeContext';
import { LandingPage } from './pages/LandingPage';
import { LoginPage } from './pages/LoginPage';
import { ModulePlaceholderPage } from './pages/ModulePlaceholderPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { RegisterPage } from './pages/RegisterPage';
import { SettingsPage } from './pages/SettingsPage';

export function App() {
  return (
    <ThemeProvider>
      <AuthProvider>
        <BrowserRouter>
          <Routes>
            <Route path="/" element={<LandingPage />} />

            <Route element={<PublicOnlyRoute />}>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/register" element={<RegisterPage />} />
            </Route>

            <Route element={<ProtectedRoute />}>
              <Route element={<AppLayout />}>
                <Route
                  path="/dashboard"
                  element={
                    <ModulePlaceholderPage
                      title="Dashboard"
                      description="Overview of your applications, upcoming interviews, and recent activity."
                      phaseLabel="Phase 8"
                    />
                  }
                />
                <Route
                  path="/applications"
                  element={
                    <ModulePlaceholderPage
                      title="Applications"
                      description="Search, filter, and manage all your job applications."
                      phaseLabel="Phase 6"
                    />
                  }
                />
                <Route
                  path="/applications/new"
                  element={
                    <ModulePlaceholderPage
                      title="Add Application"
                      description="Record a new job application."
                      phaseLabel="Phase 6"
                    />
                  }
                />
                <Route
                  path="/applications/:id"
                  element={
                    <ModulePlaceholderPage
                      title="Application Details"
                      description="View full details, notes, and linked interviews for this role."
                      phaseLabel="Phase 6"
                    />
                  }
                />
                <Route
                  path="/applications/:id/edit"
                  element={
                    <ModulePlaceholderPage
                      title="Edit Application"
                      description="Update status, details, and notes for this job application."
                      phaseLabel="Phase 6"
                    />
                  }
                />
                <Route
                  path="/interviews"
                  element={
                    <ModulePlaceholderPage
                      title="Interviews"
                      description="Track upcoming and completed interviews, notes, and outcomes."
                      phaseLabel="Phase 7"
                    />
                  }
                />
                <Route
                  path="/analytics"
                  element={
                    <ModulePlaceholderPage
                      title="Analytics"
                      description="Conversion rates, monthly activity, and source breakdown."
                      phaseLabel="Phase 8"
                    />
                  }
                />
                <Route
                  path="/goals"
                  element={
                    <ModulePlaceholderPage
                      title="Goals"
                      description="Set weekly and monthly application targets."
                      phaseLabel="Phase 9"
                    />
                  }
                />
                <Route
                  path="/follow-ups"
                  element={
                    <ModulePlaceholderPage
                      title="Follow-ups"
                      description="Track company follow-up dates and overdue reminders."
                      phaseLabel="Phase 9"
                    />
                  }
                />
                <Route path="/settings" element={<SettingsPage />} />
              </Route>
            </Route>

            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </BrowserRouter>
      </AuthProvider>
    </ThemeProvider>
  );
}

export default App;
