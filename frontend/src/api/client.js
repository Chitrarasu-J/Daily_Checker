import axios from 'axios';

const API_BASE_URL =
  import.meta.env.VITE_API_URL ||
  import.meta.env.VITE_API_BASE_URL ||
  'http://localhost:8080';

export const api = axios.create({
  baseURL: API_BASE_URL,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
});

let csrfToken = null;
const unsafeMethods = new Set(['post', 'put', 'patch', 'delete']);

export async function refreshCsrfToken() {
  const { data } = await api.get('/api/csrf');
  csrfToken = data.token;
  return csrfToken;
}

export function resetCsrfToken() {
  csrfToken = null;
}

api.interceptors.request.use(async (config) => {
  if (!unsafeMethods.has((config.method || 'get').toLowerCase())) {
    return config;
  }
  if (!csrfToken) {
    await refreshCsrfToken();
  }
  config.headers['X-XSRF-TOKEN'] = csrfToken;
  return config;
});

export function getGoogleLoginUrl() {
  return `${API_BASE_URL}/oauth2/authorization/google`;
}

export async function fetchMe() {
  const { data } = await api.get('/api/auth/me');
  return data;
}

export async function logout() {
  const { data } = await api.post('/api/auth/logout');
  return data;
}

export async function updateSchedule(payload) {
  const { data } = await api.put('/api/settings/schedule', payload);
  return data;
}

export async function saveGeminiKey(apiKey) {
  const { data } = await api.post('/api/settings/gemini-key', { apiKey });
  return data;
}

export async function listTrackers() {
  const { data } = await api.get('/api/trackers');
  return data;
}

export async function createTracker(payload) {
  const { data } = await api.post('/api/trackers', payload);
  return data;
}

export async function updateTracker(id, payload) {
  const { data } = await api.put(`/api/trackers/${id}`, payload);
  return data;
}

export async function deleteTracker(id) {
  await api.delete(`/api/trackers/${id}`);
}

export async function listEntries(trackerId) {
  const { data } = await api.get(`/api/trackers/${trackerId}/entries`);
  return data;
}

export async function syncNow() {
  const { data } = await api.post('/api/sync/now');
  return data;
}
