import { Navigate, useLocation } from 'react-router-dom';
import { useAuth, isDemoMode } from '../context/AuthContext';

export default function ProtectedRoute({ children }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  const demoRequested = new URLSearchParams(location.search).get('demo') === '1';

  if (loading) {
    return (
      <div className="min-h-screen flex items-center justify-center text-muted">
        <div className="flex items-center gap-3">
          <span className="inline-block h-5 w-5 animate-spin rounded-full border-2 border-brand-600 border-t-transparent"></span>
          <span className="text-sm font-medium">Loading your workspace...</span>
        </div>
      </div>
    );
  }

  if (!user && !(demoRequested || isDemoMode())) {
    return <Navigate to="/" replace />;
  }

  return children;
}
