export const DEMO_BANNER_MESSAGE = 'Demo Mode — Sample data loaded. Sign in with Google for live Gmail + Gemini sync.';

const STORAGE_KEY = 'dc_demo_state_v1';

function todayAt(hour, minute) {
  const d = new Date();
  d.setHours(hour, minute, 0, 0);
  return d.toISOString();
}

export function createDemoState() {
  return {
    trackers: [
      {
        id: 'demo-jobs',
        name: 'Job Applications',
        description: 'Recruiter emails and job application updates from hiring platforms.',
        columns: ['platform', 'role', 'skillsNeeded', 'applyLink', 'mailLink'],
        emptyMessage: 'No job application updates today.',
        fallbackKeywords: 'job, application, recruiter, interview, hiring, role'
      },
      {
        id: 'demo-payments',
        name: 'Payments',
        description: 'Payment confirmations, credits, and receipts.',
        columns: ['amount', 'purpose', 'time'],
        emptyMessage: 'Today no payment made.',
        fallbackKeywords: 'payment, paid, amount, receipt, credited, debited'
      },
      {
        id: 'demo-assessments',
        name: 'Assessments Pending',
        description: 'Coding tests and assessments that still need action.',
        columns: ['company', 'assessment', 'deadline', 'link'],
        emptyMessage: 'No pending assessments today.',
        fallbackKeywords: 'assessment, coding test, hackerrank, deadline, invite'
      }
    ],
    entriesById: {
      'demo-jobs': [
        {
          id: 'demo-job-1',
          mailLink: 'https://mail.google.com/mail/u/0/#inbox/demo-naukri',
          extractedData: {
            platform: 'Naukri',
            role: 'Java Developer',
            skillsNeeded: 'Java, Spring Boot, SQL',
            applyLink: 'https://www.naukri.com/job-listings-java-developer-demo',
            mailLink: 'https://mail.google.com/mail/u/0/#inbox/demo-naukri'
          }
        },
        {
          id: 'demo-job-2',
          mailLink: 'https://mail.google.com/mail/u/0/#inbox/demo-indeed',
          extractedData: {
            platform: 'Indeed',
            role: 'Backend Engineer',
            skillsNeeded: 'Java, REST APIs, PostgreSQL',
            applyLink: 'https://in.indeed.com/viewjob?jk=demo-backend-engineer',
            mailLink: 'https://mail.google.com/mail/u/0/#inbox/demo-indeed'
          }
        },
        {
          id: 'demo-job-3',
          mailLink: 'https://mail.google.com/mail/u/0/#inbox/demo-kodnest',
          extractedData: {
            platform: 'KodNest',
            role: 'Full Stack Trainee',
            skillsNeeded: 'React, Java, MongoDB',
            applyLink: 'https://www.kodnest.com/careers/full-stack-trainee-demo',
            mailLink: 'https://mail.google.com/mail/u/0/#inbox/demo-kodnest'
          }
        }
      ],
      'demo-payments': [
        {
          id: 'demo-payment-1',
          mailLink: 'https://mail.google.com/mail/u/0/#inbox/demo-payment',
          extractedData: {
            amount: '₹202',
            purpose: 'Free Fire Redeem',
            time: new Date(todayAt(9, 42)).toLocaleString('en-IN', { hour: '2-digit', minute: '2-digit', day: '2-digit', month: 'short', year: 'numeric' })
          }
        }
      ],
      'demo-assessments': [
        {
          id: 'demo-assess-1',
          mailLink: 'https://mail.google.com/mail/u/0/#inbox/demo-assessment',
          extractedData: {
            company: 'Acme Tech',
            assessment: 'Java coding test (90 min)',
            deadline: 'Tomorrow, 6:00 PM',
            link: 'https://www.hackerrank.com/test/demo-java-assessment'
          }
        }
      ]
    },
    syncCount: 0,
    nextId: 100
  };
}

export function loadDemoState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) {
      const state = createDemoState();
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
      return state;
    }
    const parsed = JSON.parse(raw);
    if (!parsed || !Array.isArray(parsed.trackers) || typeof parsed.entriesById !== 'object') {
      throw new Error('Invalid demo state');
    }
    return parsed;
  } catch {
    const state = createDemoState();
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    return state;
  }
}

export function saveDemoState(state) {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
}

export function resetDemoState() {
  localStorage.removeItem(STORAGE_KEY);
}

export function createDemoTracker(state, payload) {
  const id = `demo-tracker-${state.nextId || 100}`;
  const tracker = {
    id,
    name: payload.name,
    description: payload.description || '',
    columns: payload.columns || [],
    emptyMessage: payload.emptyMessage || '',
    fallbackKeywords: payload.fallbackKeywords || ''
  };
  const next = {
    ...state,
    trackers: [tracker, ...state.trackers],
    entriesById: { ...state.entriesById, [id]: [] },
    nextId: (state.nextId || 100) + 1
  };
  return { next, tracker };
}

export function updateDemoTracker(state, id, payload) {
  const trackers = state.trackers.map((t) => (t.id === id ? { ...t, ...payload } : t));
  return { ...state, trackers };
}

export function deleteDemoTracker(state, id) {
  const trackers = state.trackers.filter((t) => t.id !== id);
  const entriesById = { ...state.entriesById };
  delete entriesById[id];
  return { ...state, trackers, entriesById };
}

export function simulateDemoSync(state) {
  const syncCount = (state.syncCount || 0) + 1;
  const entryId = `demo-sync-${syncCount}`;
  const target = state.trackers.find((t) => t.id === 'demo-jobs') || state.trackers[0];
  if (!target) {
    return { next: { ...state, syncCount }, added: 0, targetName: null };
  }
  const row = { id: entryId, mailLink: `https://mail.google.com/mail/u/0/#inbox/${entryId}`, extractedData: {} };
  for (const col of target.columns) {
    const lc = col.toLowerCase();
    if (lc.includes('platform')) row.extractedData[col] = 'LinkedIn';
    else if (lc.includes('role') || lc.includes('assessment') || lc.includes('title')) row.extractedData[col] = 'Frontend Engineer (New)';
    else if (lc.includes('skill')) row.extractedData[col] = 'React, TypeScript, UI';
    else if (lc.includes('amount')) row.extractedData[col] = '₹499';
    else if (lc.includes('deadline') || lc.includes('time')) row.extractedData[col] = 'Today, 5:00 PM';
    else if (lc.includes('link') || lc.includes('url')) row.extractedData[col] = 'https://www.linkedin.com/jobs/view/demo-frontend-engineer';
    else row.extractedData[col] = 'Sample synced value';
  }
  if (target.columns.some((c) => c.toLowerCase() === 'maillink')) {
    row.extractedData.mailLink = row.mailLink;
  }
  const entriesById = {
    ...state.entriesById,
    [target.id]: [row, ...(state.entriesById[target.id] || [])]
  };
  return {
    next: { ...state, entriesById, syncCount },
    added: 1,
    targetName: target.name
  };
}
