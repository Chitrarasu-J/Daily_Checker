import { useState, useEffect } from 'react';
import { saveGeminiKey, updateSchedule } from '../api/client';
import { useAuth } from '../context/AuthContext';

const TIMEZONES = [
  'Asia/Kolkata',
  'UTC',
  'America/New_York',
  'America/Los_Angeles',
  'America/Chicago',
  'Europe/London',
  'Europe/Berlin',
  'Asia/Dubai',
  'Asia/Singapore',
  'Asia/Tokyo',
  'Australia/Sydney',
];

const HOUR_OPTIONS = Array.from({ length: 24 }, (_, i) => String(i).padStart(2, '0'));
const MINUTE_OPTIONS = Array.from({ length: 60 }, (_, i) => String(i).padStart(2, '0'));

function splitTime(value, fallback) {
  const m = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(value || '');
  if (m) return { hour: m[1], minute: m[2] };
  const f = /^([01]\d|2[0-3]):([0-5]\d)$/.exec(fallback);
  return { hour: f[1], minute: f[2] };
}

function formatTimeLabel(hhmm) {
  const { hour: hh, minute } = splitTime(hhmm, '00:00');
  const hour = Number(hh);
  const suffix = hour >= 12 ? 'PM' : 'AM';
  const hour12 = hour % 12 === 0 ? 12 : hour % 12;
  const label = `${hour12}:${minute} ${suffix}`;
  if (hour === 0 && minute === '00') return `00:00 (${label} - Midnight)`;
  if (hour === 12 && minute === '00') return `12:00 (${label} - Noon)`;
  return `${hh}:${minute} (${label})`;
}

export default function SettingsModal({ open, onClose }) {
  const { user, refreshUser } = useAuth();
  const [apiKey, setApiKey] = useState('');
  const [syncTime, setSyncTime] = useState('07:00');
  const [clearTime, setClearTime] = useState('00:00');
  const [timezone, setTimezone] = useState('Asia/Kolkata');
  const [savingKey, setSavingKey] = useState(false);
  const [savingSchedule, setSavingSchedule] = useState(false);
  const [keyMsg, setKeyMsg] = useState(null);
  const [scheduleMsg, setScheduleMsg] = useState(null);

  useEffect(() => {
    if (user) {
      setSyncTime(user.syncTime || '07:00');
      setClearTime(user.clearTime || '00:00');
      setTimezone(user.timezone || 'Asia/Kolkata');
    }
  }, [user, open]);

  if (!open) return null;

  const handleSaveKey = async (e) => {
    e.preventDefault();
    setKeyMsg(null);
    if (!apiKey.trim()) {
      setKeyMsg({ type: 'error', text: 'Paste your Gemini API key first.' });
      return;
    }
    setSavingKey(true);
    try {
      await saveGeminiKey(apiKey.trim());
      await refreshUser();
      setApiKey('');
      setKeyMsg({ type: 'success', text: 'Gemini key verified and saved securely.' });
    } catch (err) {
      setKeyMsg({ type: 'error', text: getErrorMessage(err, 'Could not verify the API key.') });
    } finally {
      setSavingKey(false);
    }
  };

  const handleSaveSchedule = async (e) => {
    e.preventDefault();
    setScheduleMsg(null);
    setSavingSchedule(true);
    try {
      await updateSchedule({ syncTime, clearTime, timezone });
      await refreshUser();
      setScheduleMsg({ type: 'success', text: 'Schedule saved.' });
    } catch (err) {
      setScheduleMsg({ type: 'error', text: getErrorMessage(err, 'Could not save schedule.') });
    } finally {
      setSavingSchedule(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4">
      <div className="absolute inset-0 bg-ink/30 backdrop-blur-[2px]" onClick={onClose} />
      <div className="relative z-10 w-full max-w-2xl max-h-[90vh] overflow-y-auto rounded-2xl border border-slate-200 bg-white shadow-xl">
        <div className="flex items-start justify-between border-b border-slate-100 px-6 py-5">
          <div>
            <p className="font-display text-xl font-semibold text-ink">Settings</p>
            <p className="mt-1 text-sm text-muted">Connect Gemini, set your schedule, and control how Daily Checker runs.</p>
          </div>
          <button onClick={onClose} className="btn-ghost -mr-2" aria-label="Close settings">
            <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M6 6l12 12M18 6 6 18"/></svg>
          </button>
        </div>

        <div className="space-y-8 px-6 py-6">
          <section>
            <div className="flex items-center justify-between gap-4">
              <div>
                <h3 className="text-sm font-semibold text-ink">Connections</h3>
                <p className="mt-1 text-sm text-muted">Gmail is used to read your recent emails. Gemini classifies them into your tables.</p>
              </div>
            </div>
            <div className="mt-4 flex flex-wrap gap-3">
              <StatusBadge ok={user?.gmailConnected} label={user?.gmailConnected ? 'Gmail connected' : 'Gmail not connected'} />
              <StatusBadge ok={user?.geminiConnected} label={user?.geminiConnected ? 'Gemini connected' : 'Gemini not connected'} />
            </div>
          </section>

          <section className="border-t border-slate-100 pt-6">
            <div className="flex flex-wrap items-start justify-between gap-4">
              <div>
                <h3 className="text-sm font-semibold text-ink">Gemini API key (BYOK)</h3>
                <p className="mt-1 text-sm text-muted">Your key is verified with a test call, then stored encrypted. You can replace it anytime.</p>
              </div>
              <a
                href="https://aistudio.google.com/app/apikey"
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-2 rounded-lg border border-brand-200 bg-brand-50 px-3 py-2 text-sm font-medium text-brand-700 transition hover:bg-brand-100"
              >
                <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6"/><path d="M15 3h6v6"/><path d="M10 14 21 3"/></svg>
                Get Free Gemini API Key
              </a>
            </div>
            <form onSubmit={handleSaveKey} className="mt-4 flex flex-col gap-3 sm:flex-row">
              <input
                type="password"
                className="input flex-1 font-mono text-[13px]"
                placeholder={user?.geminiConnected ? 'Paste a new key to replace the saved one' : 'Paste your Gemini API key'}
                value={apiKey}
                onChange={(e) => setApiKey(e.target.value)}
                autoComplete="off"
              />
              <button type="submit" className="btn-primary sm:w-auto" disabled={savingKey}>
                {savingKey ? 'Verifying...' : 'Verify & Save'}
              </button>
            </form>
            {keyMsg && <MessageBanner type={keyMsg.type} text={keyMsg.text} />}
            <p className="mt-3 text-xs text-muted">Tip: Without a key, Daily Checker falls back to keyword-based classification using each table's fallback keywords.</p>
          </section>

          <section className="border-t border-slate-100 pt-6">
            <h3 className="text-sm font-semibold text-ink">Daily schedule</h3>
            <p className="mt-1 text-sm text-muted">Choose when to sync emails and when to clear the previous day's entries (in your timezone).</p>
            <form onSubmit={handleSaveSchedule} className="mt-4 grid grid-cols-1 gap-4 sm:grid-cols-3">
              <TimeField
                idPrefix="syncTime"
                label="Daily sync time"
                value={syncTime}
                onChange={setSyncTime}
                hint="When Daily Checker fetches and classifies recent Gmail."
              />
              <TimeField
                idPrefix="clearTime"
                label="Daily auto-clear time"
                value={clearTime}
                onChange={setClearTime}
                hint="When yesterday's entries are cleared."
              />
              <div>
                <label className="label" htmlFor="timezone">Timezone</label>
                <select id="timezone" className="input" value={timezone} onChange={(e) => setTimezone(e.target.value)}>
                  {TIMEZONES.map((tz) => (
                    <option key={tz} value={tz}>{tz}</option>
                  ))}
                </select>
                <p className="mt-2 text-xs text-muted">Schedule uses this timezone.</p>
              </div>
              <div className="sm:col-span-3 flex items-center justify-between gap-4 pt-1">
                <p className="text-xs text-muted">Sync fetches the last 7 days of Gmail (excluding Spam/Trash) and classifies them into your tables.</p>
                <button type="submit" className="btn-primary" disabled={savingSchedule}>
                  {savingSchedule ? 'Saving...' : 'Save schedule'}
                </button>
              </div>
            </form>
            {scheduleMsg && <MessageBanner type={scheduleMsg.type} text={scheduleMsg.text} />}
          </section>
        </div>
      </div>
    </div>
  );
}

function getErrorMessage(err, fallback) {
  const status = err?.response?.status;
  const data = err?.response?.data;
  const message = data?.message || data?.error || err?.message;
  const parts = [];
  if (status) parts.push(`HTTP ${status}`);
  if (message && typeof message === 'string') parts.push(message);
  return parts.length ? parts.join(' - ') : fallback;
}

function StatusBadge({ ok, label }) {
  return (
    <span className={`inline-flex items-center gap-2 rounded-full px-3 py-1.5 text-xs font-semibold ${ok ? 'bg-emerald-50 text-emerald-700 ring-1 ring-emerald-200' : 'bg-amber-50 text-amber-700 ring-1 ring-amber-200'}`}>
      <span className={`h-1.5 w-1.5 rounded-full ${ok ? 'bg-emerald-500' : 'bg-amber-500'}`} />
      {label}
    </span>
  );
}

function MessageBanner({ type, text }) {
  const styles = type === 'success'
    ? 'bg-emerald-50 text-emerald-800 ring-emerald-200'
    : 'bg-rose-50 text-rose-800 ring-rose-200';
  return (
    <div className={`mt-3 rounded-lg px-3 py-2 text-sm ring-1 ${styles}`}>
      {text}
    </div>
  );
}

function TimeField({ idPrefix, label, value, onChange, hint }) {
  const { hour, minute } = splitTime(value, '00:00');
  return (
    <div>
      <label className="label" htmlFor={`${idPrefix}-hour`}>{label}</label>
      <div className="grid grid-cols-2 gap-2">
        <select
          id={`${idPrefix}-hour`}
          className="input"
          value={hour}
          onChange={(e) => onChange(`${e.target.value}:${minute}`)}
          aria-label={`${label} hour`}
        >
          {HOUR_OPTIONS.map((h) => (
            <option key={h} value={h}>{h}</option>
          ))}
        </select>
        <select
          id={`${idPrefix}-minute`}
          className="input"
          value={minute}
          onChange={(e) => onChange(`${hour}:${e.target.value}`)}
          aria-label={`${label} minute`}
        >
          {MINUTE_OPTIONS.map((m) => (
            <option key={m} value={m}>{m}</option>
          ))}
        </select>
      </div>
      <p className="mt-2 text-xs text-muted">{formatTimeLabel(`${hour}:${minute}`)}</p>
      <p className="mt-1 text-[11px] text-slate-400">{hint} (24-hour saved as {hour}:{minute})</p>
    </div>
  );
}
