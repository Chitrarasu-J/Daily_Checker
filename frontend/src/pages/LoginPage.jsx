import { useEffect } from 'react';
import { useNavigate, useLocation } from 'react-router-dom';
import { getGoogleLoginUrl } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { resetDemoState } from '../demo/demoData';

export default function LoginPage() {
  const { user, loading } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  useEffect(() => {
    if (!loading && user) {
      navigate('/dashboard', { replace: true });
    }
  }, [user, loading, navigate]);

  const params = new URLSearchParams(location.search);
  const error = params.get('error');

  const handleTryDemo = () => {
    resetDemoState();
    localStorage.setItem('dc_demo_mode', '1');
    navigate('/dashboard?demo=1');
  };

  return (
    <div className="min-h-screen px-5 py-10 sm:px-8">
      <div className="mx-auto max-w-6xl">
        <header className="flex items-center justify-between">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-600 text-white shadow-sm">
              <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M9 11l2 2 4-4"/><path d="M20 12a8 8 0 1 1-16 0 8 8 0 0 1 16 0Z"/></svg>
            </div>
            <span className="font-display text-xl font-semibold tracking-tight text-ink">Daily Checker</span>
          </div>
          <a
            href="https://aistudio.google.com/app/apikey"
            target="_blank"
            rel="noreferrer"
            className="hidden sm:inline-flex items-center gap-2 text-sm font-medium text-muted hover:text-ink"
          >
            Get a free Gemini key
            <svg className="h-4 w-4" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M7 17 17 7"/><path d="M7 7h10v10"/></svg>
          </a>
        </header>

        <main className="mt-14 grid grid-cols-1 items-center gap-12 lg:grid-cols-2 lg:gap-16">
          <div className="max-w-xl">
            <p className="inline-flex items-center gap-2 rounded-full border border-brand-200 bg-brand-50 px-3 py-1 text-xs font-semibold text-brand-700">
              <span className="h-1.5 w-1.5 rounded-full bg-brand-500"></span>
              Your inbox, turned into a daily dashboard
            </p>
            <h1 className="mt-6 font-display text-4xl font-semibold leading-[1.1] tracking-tight text-ink sm:text-5xl">
              Stop rereading emails.
              <span className="block text-brand-600">See what matters.</span>
            </h1>
            <p className="mt-5 text-base leading-relaxed text-muted sm:text-lg">
              Daily Checker connects to your Gmail, reads the last 24 hours of messages, and sorts them into
              <span className="text-ink font-medium"> your own custom tracker tables</span> — jobs, payments, schedules, anything.
              Bring your own free Gemini key for smart extraction, or use keyword rules.
            </p>

            <div className="mt-8 flex flex-col items-start gap-4 sm:flex-row sm:items-center">
              <a href={getGoogleLoginUrl()} className="btn-primary px-6 py-3 text-base w-full sm:w-auto">
                <svg className="h-5 w-5" viewBox="0 0 24 24" aria-hidden="true">
                  <path fill="#fff" fillOpacity=".9" d="M21.35 11.1H12.18v2.96h5.26c-.23 1.5-1.74 4.39-5.26 4.39-3.17 0-5.75-2.62-5.75-5.85s2.58-5.85 5.75-5.85c1.8 0 3.01.77 3.7 1.43l2.52-2.43C16.78 4.2 14.7 3.3 12.18 3.3 7.32 3.3 3.38 7.25 3.38 12.1s3.94 8.8 8.8 8.8c5.08 0 8.45-3.57 8.45-8.6 0-.58-.06-1.02-.14-1.45Z"/>
                </svg>
                Sign in with Google
              </a>
              <button type="button" onClick={handleTryDemo} className="btn-secondary px-6 py-3 text-base w-full sm:w-auto">
                <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8"><path d="M5 3l14 9-14 9V3Z"/></svg>
                Try Live Demo
              </button>
              <p className="text-xs text-muted max-w-[260px]">Read-only Gmail access. We never send email or modify your inbox.</p>
            </div>

            {error && (
              <div className="mt-5 rounded-lg bg-rose-50 px-4 py-3 text-sm text-rose-800 ring-1 ring-rose-200">
                Sign-in failed. Please try again. If the issue persists, check that your Google OAuth redirect URL is configured.
              </div>
            )}

            <ul className="mt-10 space-y-4">
              <Feature icon={<IconTable />} title="Custom tracker tables" text="Define the columns you care about. Job links, amounts, times — your schema, your rules." />
              <Feature icon={<IconClock />} title="Runs on your schedule" text="Pick a daily sync time and an auto-clear time. It keeps itself tidy." />
              <Feature icon={<IconShield />} title="Private by design" text="Your Gemini key and Google tokens are encrypted at rest. Data stays in your own database." />
            </ul>
          </div>

          <div className="relative">
            <div className="absolute -inset-4 -z-10 rounded-[2rem] bg-gradient-to-br from-brand-100/60 via-white to-amber-50/60 blur-1"></div>
            <div className="card p-5 sm:p-6">
              <div className="flex items-center justify-between border-b border-slate-100 pb-4">
                <div>
                  <p className="font-display text-base font-semibold text-ink">Today's dashboard</p>
                  <p className="text-xs text-muted mt-0.5">Synced at 07:00 AM · Asia/Kolkata</p>
                </div>
                <span className="rounded-full bg-emerald-50 px-2.5 py-1 text-[11px] font-semibold text-emerald-700 ring-1 ring-emerald-200">Live</span>
              </div>

              <div className="mt-5">
                <p className="text-xs font-semibold uppercase tracking-wider text-slate-500 mb-3">Job Applications</p>
                <div className="overflow-hidden rounded-lg border border-slate-200">
                  <table className="w-full text-left text-xs">
                    <thead className="bg-slate-50 text-slate-500">
                      <tr>
                        <th className="px-3 py-2 font-semibold">Platform</th>
                        <th className="px-3 py-2 font-semibold">Role</th>
                        <th className="px-3 py-2 font-semibold">Link</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-slate-100 bg-white">
                      <tr>
                        <td className="px-3 py-2.5 text-ink">LinkedIn</td>
                        <td className="px-3 py-2.5 text-ink">Frontend Engineer</td>
                        <td className="px-3 py-2.5 text-brand-700 font-medium">Open link ↗</td>
                      </tr>
                      <tr>
                        <td className="px-3 py-2.5 text-ink">Wellfound</td>
                        <td className="px-3 py-2.5 text-ink">React Developer</td>
                        <td className="px-3 py-2.5 text-brand-700 font-medium">Open link ↗</td>
                      </tr>
                    </tbody>
                  </table>
                </div>
              </div>

              <div className="mt-5">
                <p className="text-xs font-semibold uppercase tracking-wider text-slate-500 mb-3">Payments</p>
                <div className="rounded-lg border border-dashed border-slate-200 bg-slate-50/60 px-4 py-6 text-center">
                  <p className="text-sm text-muted">Today no payment made.</p>
                </div>
              </div>

              <div className="mt-5 flex items-center gap-2 text-[11px] text-slate-400">
                <svg className="h-3.5 w-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2"><path d="M12 22s8-4 8-10V7l-8-4-8 4v5c0 6 8 10 8 10Z"/></svg>
                <span>Gmail read-only · Encrypted at rest · You own your data</span>
              </div>
            </div>
          </div>
        </main>
      </div>
    </div>
  );
}

function Feature({ icon, title, text }) {
  return (
    <li className="flex gap-3">
      <div className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg bg-white text-brand-700 ring-1 ring-slate-200 shadow-sm">
        {icon}
      </div>
      <div>
        <p className="text-sm font-semibold text-ink">{title}</p>
        <p className="mt-0.5 text-sm text-muted leading-relaxed">{text}</p>
      </div>
    </li>
  );
}

function IconTable() {
  return <svg className="h-4.5 w-4.5" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8"><path d="M3 3h18v18H3z"/><path d="M3 9h18M9 21V9"/></svg>;
}
function IconClock() {
  return <svg className="h-4.5 w-4.5" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 3"/></svg>;
}
function IconShield() {
  return <svg className="h-4.5 w-4.5" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8"><path d="M12 22s8-4 8-10V7l-8-4-8 4v5c0 6 8 10 8 10Z"/><path d="m9 12 2 2 4-4"/></svg>;
}
