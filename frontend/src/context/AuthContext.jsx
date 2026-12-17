import { createContext, useContext, useEffect, useState, useCallback } from 'react';
import { fetchMe, logout as apiLogout, refreshCsrfToken, resetCsrfToken } from '../api/client';

const AuthContext = createContext(null);
const DEMO_KEY = 'dc_demo_mode';

const DEMO_USER = {
  name: 'Demo Recruiter',
  email: 'demo@dailychecker.app',
  gmailConnected: false,
  geminiConnected: false,
  syncTime: '07:00',
  clearTime: '00:00',
  timezone: 'Asia/Kolkata',
  demo: true
};

export function isDemoMode() {
  return localStorage.getItem(DEMO_KEY) === '1';
}

export function enableDemoMode() {
  localStorage.setItem(DEMO_KEY, '1');
}

export function disableDemoMode() {
  localStorage.removeItem(DEMO_KEY);
}

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [demoMode, setDemoMode] = useState(isDemoMode());

  const refreshUser = useCallback(async () => {
    if (isDemoMode()) {
      setDemoMode(true);
      setUser(DEMO_USER);
      setLoading(false);
      return DEMO_USER;
    }
    try {
      await refreshCsrfToken();
      const me = await fetchMe();
      setUser(me);
      return me;
    } catch (err) {
      setUser(null);
      return null;
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refreshUser();
  }, [refreshUser]);

  const logout = async () => {
    if (isDemoMode()) {
      disableDemoMode();
      setDemoMode(false);
      setUser(null);
      return;
    }
    try {
      await apiLogout();
    } finally {
      resetCsrfToken();
      setUser(null);
    }
  };

  const enterDemo = useCallback(() => {
    enableDemoMode();
    setDemoMode(true);
    setUser(DEMO_USER);
    setLoading(false);
  }, []);

  return (
    <AuthContext.Provider value={{ user, setUser, loading, refreshUser, logout, demoMode, enterDemo }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
