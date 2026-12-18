import { useEffect, useState, useCallback } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useAuth, isDemoMode } from '../context/AuthContext';
import { listTrackers, listEntries, createTracker, updateTracker, deleteTracker, syncNow } from '../api/client';
import SettingsModal from '../components/SettingsModal';
import TrackerModal from '../components/TrackerModal';
import TrackerCard from '../components/TrackerCard';
import { DEMO_BANNER_MESSAGE, loadDemoState, saveDemoState, resetDemoState, createDemoState, createDemoTracker, updateDemoTracker, deleteDemoTracker, simulateDemoSync } from '../demo/demoData';

function formatTimeLabel(hhmm) {
  const m = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(hhmm || '');
  if (!m) return hhmm || '--:--';
  const hour = Number(m[1]);
  const minute = m[2];
  const suffix = hour >= 12 ? 'PM' : 'AM';
  const hour12 = hour % 12 === 0 ? 12 : hour % 12;
  const label = `${hour12}:${minute} ${suffix}`;
  if (hour === 0 && minute === '00') return `00:00 (${label} - Midnight)`;
  if (hour === 12 && minute === '00') return `12:00 (${label} - Noon)`;
  return `${m[1]}:${minute} (${label})`;
}

export default function DashboardPage() {
  const { user, logout, enterDemo } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const demoRequested = new URLSearchParams(location.search).get('demo') === '1';
  const demo = demoRequested || isDemoMode();
  const [trackers, setTrackers] = useState([]);
  const [entriesById, setEntriesById] = useState({});
  const [loadingTrackers, setLoadingTrackers] = useState(true);
  const [loadingEntries, setLoadingEntries] = useState({});
  const [syncing, setSyncing] = useState(false);
  const [syncMsg, setSyncMsg] = useState(null);
  const [showSettings, setShowSettings] = useState(false);
  const [showTrackerModal, setShowTrackerModal] = useState(false);
  const [editingTracker, setEditingTracker] = useState(null);
  const [activeTab, setActiveTab] = useState('all');

  useEffect(() => {
    if (demoRequested) {
      localStorage.setItem('dc_demo_mode', '1');
      enterDemo();
    }
  }, [demoRequested, enterDemo]);

  const loadEntriesFor = useCallback(async (trackerList) => {
    if (demo) return;
    const nextLoading = {};
    trackerList.forEach((t) => { nextLoading[t.id] = true; });
    setLoadingEntries((prev) => ({ ...prev, ...nextLoading }));

    const results = await Promise.all(
      trackerList.map(async (t) => {
        try {
          const entries = await listEntries(t.id);
          return { id: t.id, entries };
        } catch {
          return { id: t.id, entries: [] };
        }
      })
    );

    setEntriesById((prev) => {
      const next = { ...prev };
      results.forEach((r) => { next[r.id] = r.entries; });
      return next;
    });
    setLoadingEntries((prev) => {
      const next = { ...prev };
      trackerList.forEach((t) => { next[t.id] = false; });
      return next;
    });
  }, [demo]);

  const loadTrackers = useCallback(async () => {
    setLoadingTrackers(true);
    try {
      if (demo) {
        const state = loadDemoState();
        setTrackers(state.trackers);
        setEntriesById(state.entriesById || {});
        return;
      }
      const data = await listTrackers();
      setTrackers(data);
      if (data.length > 0) {
        await loadEntriesFor(data);
      } else {
        setEntriesById({});
      }
    } finally {
      setLoadingTrackers(false);
    }
  }, [demo, loadEntriesFor]);

  useEffect(() => {
    loadTrackers();
  }, [loadTrackers]);

  // Prompt first-time setup if Gemini not connected
  useEffect(() => {
    if (!demo && user && !user.geminiConnected) {
      const seen = sessionStorage.getItem('dc_settings_prompted');
      if (!seen) {
        setShowSettings(true);
        sessionStorage.setItem('dc_settings_prompted', '1');
      }
    }
  }, [demo, user]);

  const handleSync = async () => {
    setSyncing(true);
    setSyncMsg(null);
    try {
      if (demo) {
        await new Promise((resolve) => setTimeout(resolve, 900));
        const state = loadDemoState();
        const { next, added, targetName } = simulateDemoSync(state);
        saveDemoState(next);
        setTrackers(next.trackers);
        setEntriesById(next.entriesById);
        setSyncMsg({
          type: 'success',
          text: added > 0
            ? `Demo sync complete · ${added} sample entr${added === 1 ? 'y' : 'ies'} added to ${targetName}. (No real Gmail/Gemini call.)`
            : 'Demo sync complete · no tracker tables to update.'
        });
        return;
      }
            const result = await syncNow();
      const base = result.message || `Fetched ${result.emailsFetched ?? 0} emails. Saved ${result.entriesSaved ?? 0} entries using ${result.classifierUsed || 'classifier'}.`;
      const detail = [result.warning, result.error].filter(Boolean).join(' ');
      const text = detail && !base.includes(detail) ? `${base} ${detail}` : base;
      setSyncMsg({
        type: result.error ? 'error' : (result.warning ? 'warning' : 'success'),
        text,
      });
      await loadTrackers();
    } catch (err) {
      const status = err?.response?.status;
      const msg = err?.response?.data?.message || err?.message || 'Sync failed. Check your Gmail connection and try again.';
      setSyncMsg({ type: 'error', text: status ? `HTTP ${status} - ${msg}` : msg });
    } finally {
      setSyncing(false);
    }
  };

  const handleCreate = () => {
    setEditingTracker(null);
    setShowTrackerModal(true);
  };

  const handleEdit = (tracker) => {
    setEditingTracker(tracker);
    setShowTrackerModal(true);
  };

  const handleSaveTracker = async (payload) => {
    if (demo) {
      const state = loadDemoState();
      const next = editingTracker
        ? updateDemoTracker(state, editingTracker.id, payload)
        : createDemoTracker(state, payload).next;
      saveDemoState(next);
      setTrackers(next.trackers);
      setEntriesById(next.entriesById);
      return;
    }
    if (editingTracker) {
      await updateTracker(editingTracker.id, payload);
    } else {
      await createTracker(payload);
    }
    await loadTrackers();
  };

  const handleDelete = async (id) => {
    if (demo) {
      const next = deleteDemoTracker(loadDemoState(), id);
      saveDemoState(next);
      setTrackers(next.trackers);
      setEntriesById(next.entriesById);
      if (activeTab === String(id)) setActiveTab('all');
      return;
    }
    await deleteTracker(id);
    setTrackers((prev) => prev.filter((t) => t.id !== id));
    setEntriesById((prev) => {
      const next = { ...prev };
      delete next[id];
      return next;
    });
    if (activeTab === String(id)) setActiveTab('all');
  };

  const handleExitDemo = async () => {
    resetDemoState();
    await logout();
    navigate('/', { replace: true });
  };

  const visibleTrackers = activeTab === 'all'
    ? trackers
    : trackers.filter((t) => String(t.id) === activeTab);

  const totalEntries = Object.values(entriesById).reduce((sum, arr) => sum + (arr?.length || 0), 0);

  return (
    <div className="min-h-screen">
      <header className="sticky top-0 z-30 border-b border-slate-200/70 bg-[#fafaf8]/85 backdrop-blur">
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-4 px-4 py-3 sm:px-6">
          <div className="flex items-center gap-3">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-brand-600 text-white shadow-sm">
              <svg className="h-4.5 w-4.5" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M9 11l2 2 4-4"/><path d="M20 12a8 8 0 1 1-16 0 8 8 0 0 1 16 0Z"/></svg>
            </div>
            <div>
              <p className="font-display text-lg font-semibold text-ink leading-tight">Daily Checker</p>
              <p className="text-[11px] text-muted hidden sm:block">Automated email tracker dashboard</p>
            </div>
          </div>
          <div className="flex items-center gap-2 sm:gap-3">
            <button onClick={() => setShowSettings(true)} className="btn-ghost" title="Settings">
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8"><path d="M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 1-1.82 0l-.16-.09a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.17a2 2 0 0 1-1 1.72l-.15.1a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.16-.1a2 2 0 0 1 1.82 0l.15.09a2 2 0 0 1 1 1.74V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 1 1.82 0l.16.09a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.1a2 2 0 0 1-1-1.72v-.17a2 2 0 0 1 1-1.72l.15-.1a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.16.1a2 2 0 0 1-1.82 0l-.15-.1a2 2 0 0 1-1-1.74V4a2 2 0 0 0-2-2Z"/><circle cx="12" cy="12" r="3"/></svg>
              <span className="hidden sm:inline">Settings</span>
            </button>
            <div className="hidden sm:flex items-center gap-3 pl-3 ml-1 border-l border-slate-200">
              <div className="text-right">
                <p className="text-sm font-medium text-ink leading-tight">{user?.name || 'User'}</p>
                <p className="text-[11px] text-muted">{user?.email}</p>
              </div>
              <div className="flex h-9 w-9 items-center justify-center rounded-full bg-brand-100 text-brand-700 text-sm font-semibold">
                {(user?.name || user?.email || 'U').charAt(0).toUpperCase()}
              </div>
            </div>
            <button onClick={logout} className="btn-ghost text-rose-600 hover:bg-rose-50 hover:text-rose-700">
              <span className="hidden sm:inline">Sign out</span>
              <svg className="h-5 w-5 sm:hidden" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><path d="M16 17l5-5-5-5"/><path d="M21 12H9"/></svg>
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6 sm:py-8">
        {demo && (
          <div className="mb-6 flex flex-col gap-3 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-start gap-3">
              <span className="mt-0.5 inline-flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-amber-100 text-amber-700 ring-1 ring-amber-200">
                <svg className="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M12 8v5"/><path d="M12 16h.01"/><path d="M10.3 4.5l-7.4 12.8A2 2 0 0 0 4.6 20h14.8a2 2 0 0 0 1.7-2.7l-7.4-12.8a2 2 0 0 0-3.4 0Z"/></svg>
              </span>
              <p><span className="font-semibold">Demo Mode.</span> {DEMO_BANNER_MESSAGE.replace('Demo Mode — ', '')}</p>
            </div>
            <div className="flex items-center gap-2">
              <button onClick={() => { const next = createDemoState(); saveDemoState(next); setTrackers(next.trackers); setEntriesById(next.entriesById); }} className="btn-ghost text-amber-800 hover:bg-amber-100">Reset sample data</button>
              <button onClick={handleExitDemo} className="btn-secondary border-amber-300 bg-white text-amber-800 hover:bg-amber-100">Exit Demo</button>
            </div>
          </div>
        )}
        <div className="flex flex-col gap-5 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <p className="text-sm font-medium text-brand-700">Welcome back{user?.name ? `, ${user.name.split(' ')[0]}` : ''}</p>
            <h1 className="mt-1 font-display text-2xl sm:text-3xl font-semibold tracking-tight text-ink">Your daily tracker</h1>
            <p className="mt-2 text-sm text-muted">
              {trackers.length === 0
                ? 'Create your first tracker table to start classifying emails.'
                : `${trackers.length} table${trackers.length === 1 ? '' : 's'} · ${totalEntries} entr${totalEntries === 1 ? 'y' : 'ies'} today · ${demo ? 'Sample demo data (local only)' : `Sync ${user?.syncTime || '07:00'} · Clear ${user?.clearTime || '00:00'} (${user?.timezone || 'Asia/Kolkata'})`}`}
            </p>
          </div>
          <div className="flex items-center gap-3">
            <button onClick={handleSync} className="btn-secondary" disabled={syncing}>
              <svg className={`h-4 w-4 ${syncing ? 'animate-spin' : ''}`} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M21 12a9 9 0 1 1-2.64-6.36"/><path d="M21 3v6h-6"/></svg>
              {syncing ? 'Syncing...' : 'Sync Now'}
            </button>
            <button onClick={handleCreate} className="btn-primary">
              <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M12 5v14M5 12h14"/></svg>
              Create New Table
            </button>
          </div>
        </div>

        {syncMsg && (
          <div className={`mt-5 rounded-lg px-4 py-3 text-sm ring-1 ${syncMsg.type === 'success' ? 'bg-emerald-50 text-emerald-800 ring-emerald-200' : syncMsg.type === 'warning' ? 'bg-amber-50 text-amber-800 ring-amber-200' : 'bg-rose-50 text-rose-800 ring-rose-200'}`}>
            <div className="flex items-start justify-between gap-3">
              <span>{syncMsg.text}</span>
              <button onClick={() => setSyncMsg(null)} className="text-current opacity-60 hover:opacity-100">
                <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M6 6l12 12M18 6 6 18"/></svg>
              </button>
            </div>
          </div>
        )}

        {/* Status strip */}
        <div className="mt-6 grid grid-cols-1 gap-3 sm:grid-cols-3">
          <StatusCard
            label="Gmail"
            ok={user?.gmailConnected}
            okText="Connected (read-only)"
            badText="Not connected"
            hint="Fetches recent Gmail (last 7 days, excl. spam/trash)."
          />
          <StatusCard
            label="Gemini classifier"
            ok={user?.geminiConnected}
            okText="API key saved"
            badText="No key (keyword fallback)"
            hint="Powers smart classification & extraction."
            action={!user?.geminiConnected ? { label: 'Add key', onClick: () => setShowSettings(true) } : null}
          />
          <div className="rounded-xl border border-slate-200/70 bg-white px-4 py-4 shadow-sm">
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">Schedule</p>
            <p className="mt-2 text-sm font-medium text-ink">Sync {user?.syncTime || '07:00'} · Clear {user?.clearTime || '00:00'}</p>
            <p className="mt-1 text-xs text-muted">{user?.timezone || 'Asia/Kolkata'}</p>
          </div>
        </div>

        {/* Tabs */}
        {trackers.length > 0 && (
          <div className="mt-8 border-b border-slate-200">
            <div className="flex gap-1 overflow-x-auto">
              <button
                onClick={() => setActiveTab('all')}
                className={`whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium transition ${activeTab === 'all' ? 'border-brand-600 text-brand-700' : 'border-transparent text-muted hover:text-ink hover:border-slate-300'}`}
              >
                All tables
              </button>
              {trackers.map((t) => (
                <button
                  key={t.id}
                  onClick={() => setActiveTab(String(t.id))}
                  className={`whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium transition ${activeTab === String(t.id) ? 'border-brand-600 text-brand-700' : 'border-transparent text-muted hover:text-ink hover:border-slate-300'}`}
                >
                  {t.name}
                  <span className="ml-2 text-xs text-slate-400">{(entriesById[t.id] || []).length}</span>
                </button>
              ))}
            </div>
          </div>
        )}

        <div className="mt-6 space-y-6">
          {loadingTrackers ? (
            <div className="card flex items-center justify-center gap-3 py-16 text-muted">
              <span className="inline-block h-5 w-5 animate-spin rounded-full border-2 border-brand-600 border-t-transparent"></span>
              <span className="text-sm">Loading your trackers...</span>
            </div>
          ) : trackers.length === 0 ? (
            <EmptyState onCreate={handleCreate} onOpenSettings={() => setShowSettings(true)} hasGemini={user?.geminiConnected} />
          ) : (
            visibleTrackers.map((t) => (
              <TrackerCard
                key={t.id}
                table={t}
                entries={entriesById[t.id] || []}
                loading={!!loadingEntries[t.id]}
                onEdit={handleEdit}
                onDelete={handleDelete}
              />
            ))
          )}
        </div>
      </main>

      <footer className="mx-auto max-w-7xl px-4 py-8 sm:px-6 text-center text-xs text-slate-400">
        <p>Daily Checker · Your data stays in your database. Gmail access is read-only.</p>
      </footer>

      <SettingsModal open={showSettings} onClose={() => setShowSettings(false)} />
      <TrackerModal
        open={showTrackerModal}
        onClose={() => { setShowTrackerModal(false); setEditingTracker(null); }}
        onSave={handleSaveTracker}
        initial={editingTracker}
      />
    </div>
  );
}

function StatusCard({ label, ok, okText, badText, hint, action }) {
  return (
    <div className="rounded-xl border border-slate-200/70 bg-white px-4 py-4 shadow-sm">
      <div className="flex items-center justify-between gap-3">
        <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">{label}</p>
        <span className={`h-2 w-2 rounded-full ${ok ? 'bg-emerald-500' : 'bg-amber-400'}`}></span>
      </div>
      <p className={`mt-2 text-sm font-medium ${ok ? 'text-ink' : 'text-amber-700'}`}>{ok ? okText : badText}</p>
      <div className="mt-1 flex items-center justify-between gap-2">
        <p className="text-xs text-muted">{hint}</p>
        {action && (
          <button onClick={action.onClick} className="text-xs font-semibold text-brand-700 hover:text-brand-600 underline decoration-brand-200 underline-offset-2">
            {action.label}
          </button>
        )}
      </div>
    </div>
  );
}

function EmptyState({ onCreate, onOpenSettings, hasGemini }) {
  return (
    <div className="card px-6 py-14 text-center">
      <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-brand-50 text-brand-700 ring-1 ring-brand-100">
        <svg className="h-7 w-7" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8"><path d="M3 3h18v18H3z"/><path d="M3 9h18M9 21V9"/></svg>
      </div>
      <h2 className="mt-5 font-display text-xl font-semibold text-ink">Create your first tracker table</h2>
      <p className="mx-auto mt-2 max-w-md text-sm text-muted">
        Tell Daily Checker what to look for. For example, a "Job Applications" table with columns like platform, role, skillsNeeded, and applyLink.
      </p>
      <div className="mt-6 flex flex-col sm:flex-row items-center justify-center gap-3">
        <button onClick={onCreate} className="btn-primary">
          <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M12 5v14M5 12h14"/></svg>
          Create New Table
        </button>
        {!hasGemini && (
          <button onClick={onOpenSettings} className="btn-secondary">
            Add Gemini key
          </button>
        )}
      </div>
      <div className="mx-auto mt-8 grid max-w-2xl grid-cols-1 gap-3 text-left sm:grid-cols-3">
        <SampleCard name="Job Applications" cols="platform, role, applyLink" />
        <SampleCard name="Payments" cols="amount, purpose, time" />
        <SampleCard name="Today Schedule" cols="event, time, location" />
      </div>
    </div>
  );
}

function SampleCard({ name, cols }) {
  return (
    <div className="rounded-lg border border-slate-200 bg-slate-50/60 px-4 py-3">
      <p className="text-sm font-medium text-ink">{name}</p>
      <p className="mt-1 text-xs text-muted font-mono">{cols}</p>
    </div>
  );
}
