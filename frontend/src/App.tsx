import { BrowserRouter as Router, Routes, Route, Link } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import AppLayout from './components/layout/AppLayout';
import ProtectedRoute from './components/common/ProtectedRoute';
import AreaRoute from './components/common/AreaRoute';
import Login from './pages/Login';
import AdminLogin from './pages/AdminLogin';
import Register from './pages/Register';
import Dashboard from './pages/Dashboard';
import Companies from './pages/Companies';
import CompanyDetail from './pages/CompanyDetail';
import LogExperience from './pages/LogExperience';
import Profile from './pages/Profile';
import Analytics from './pages/Analytics';
import AdminPanel from './pages/AdminPanel';
import Landing from './pages/Landing';

function App() {
  return (
    <AuthProvider>
      <Router>
          <Routes>
            {/* Public Routes */}
            <Route path="/" element={<Landing />} />
            <Route path="/login" element={<Login />} />
            <Route path="/admin/login" element={<AdminLogin />} />
            <Route path="/register" element={<Register />} />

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
              <Route path="/log-experience" element={<LogExperience />} />
              <Route path="/profile" element={<Profile />} />
              <Route path="/analytics" element={<Analytics />} />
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
      </Router>
    </AuthProvider>
  );
}

export default App;
