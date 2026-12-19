import { lazy, Suspense } from 'react';
import { BrowserRouter as Router, Routes, Route, Link } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import AppLayout from './components/layout/AppLayout';
import ProtectedRoute from './components/common/ProtectedRoute';
import AreaRoute from './components/common/AreaRoute';
import Landing from './pages/Landing';

// Each page is its own chunk, so the landing page doesn't download charts or the admin console
const Login = lazy(() => import('./pages/Login'));
const AdminLogin = lazy(() => import('./pages/AdminLogin'));
const Register = lazy(() => import('./pages/Register'));
const ForgotPassword = lazy(() => import('./pages/ForgotPassword'));
const ResetPassword = lazy(() => import('./pages/ResetPassword'));
const VerifyEmail = lazy(() => import('./pages/VerifyEmail'));
const Dashboard = lazy(() => import('./pages/Dashboard'));
const Companies = lazy(() => import('./pages/Companies'));
const CompanyDetail = lazy(() => import('./pages/CompanyDetail'));
const ExperienceSearch = lazy(() => import('./pages/ExperienceSearch'));
const LogExperience = lazy(() => import('./pages/LogExperience'));
const Profile = lazy(() => import('./pages/Profile'));
const Analytics = lazy(() => import('./pages/Analytics'));
const Settings = lazy(() => import('./pages/Settings'));
const AdminPanel = lazy(() => import('./pages/AdminPanel'));

const PageFallback = () => <div className="h-64 rounded-lg shimmer" aria-busy="true" aria-label="Loading" />;

function App() {
  return (
    <AuthProvider>
      <Router>
        <Suspense fallback={<PageFallback />}>
          <Routes>
            {/* Public Routes */}
            <Route path="/" element={<Landing />} />
            <Route path="/login" element={<Login />} />
            <Route path="/admin/login" element={<AdminLogin />} />
            <Route path="/register" element={<Register />} />
            <Route path="/forgot-password" element={<ForgotPassword />} />
            <Route path="/reset-password" element={<ResetPassword />} />
            <Route path="/verify-email" element={<VerifyEmail />} />

            {/* Student app */}
            <Route
              element={
                <ProtectedRoute>
                  <AreaRoute area="student">
                    <AppLayout />
                  </AreaRoute>
                </ProtectedRoute>
              }
            >
              <Route path="/dashboard" element={<Dashboard />} />
              <Route path="/companies" element={<Companies />} />
              <Route path="/companies/:id" element={<CompanyDetail />} />
              <Route path="/experiences" element={<ExperienceSearch />} />
              <Route path="/log-experience" element={<LogExperience />} />
              <Route path="/profile" element={<Profile />} />
              <Route path="/analytics" element={<Analytics />} />
              <Route path="/settings" element={<Settings />} />
            </Route>

            {/* Admin console: separate area, admins only */}
            <Route
              element={
                <ProtectedRoute>
                  <AreaRoute area="admin">
                    <AppLayout />
                  </AreaRoute>
                </ProtectedRoute>
              }
            >
              <Route path="/admin" element={<AdminPanel />} />
            </Route>

            {/* 404 */}
            <Route
              path="*"
              element={
                <div className="min-h-screen flex items-center justify-center text-center">
                  <div>
                    <p className="label-mono">Error 404</p>
                    <h1 className="mt-2 text-2xl font-semibold tracking-tight">Page not found</h1>
                    <Link to="/dashboard" className="mt-6 inline-block text-sm text-surface-300 hover:text-surface-100">
                      ← Back to the app
                    </Link>
                  </div>
                </div>
              }
            />
          </Routes>
        </Suspense>
      </Router>
    </AuthProvider>
  );
}

export default App;
