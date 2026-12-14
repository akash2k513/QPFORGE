// The short-lived access token lives only in memory (not localStorage), so scripts on the page can't steal it
// from storage. The long-lived refresh token is an HttpOnly cookie the browser sends to /api/auth only.
let accessToken = null;
let onAuthLost = () => {};
let refreshing = null;

export const setAuthLostHandler = (fn) => { onAuthLost = fn; };

async function handle(r) {
  if (!r.ok) {
    let msg = r.statusText || 'Request failed';
    try { const b = await r.json(); msg = b.message || b.detail || msg; } catch { /* no body */ }
    throw new Error(msg);
  }
  const t = await r.text();
  return t ? JSON.parse(t) : null;
}

function startSession(r) { accessToken = r.accessToken; return r; }

function refresh() {
  if (!refreshing) {
    refreshing = fetch('/api/auth/refresh', { method: 'POST' }).then(handle).then(startSession).finally(() => { refreshing = null; });
  }
  return refreshing;
}

async function raw(url, opts = {}, retry = true) {
  const headers = { ...(opts.headers || {}) };
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;
  const r = await fetch('/api' + url, { ...opts, headers });
  if (r.status === 401 && retry && !url.startsWith('/auth/')) {
    try { await refresh(); } catch { accessToken = null; onAuthLost(); throw new Error('Your session expired. Please sign in again.'); }
    return raw(url, opts, false);
  }
  return r;
}

const call = (url, method = 'GET', body) =>
  raw(url, { method, headers: body ? { 'Content-Type': 'application/json' } : {}, body: body ? JSON.stringify(body) : undefined }).then(handle);

export const api = {
  // auth
  restore: () => refresh(),
  login: (email, password) => call('/auth/login', 'POST', { email, password }).then(startSession),
  register: (name, email, password) => call('/auth/register', 'POST', { name, email, password }).then(startSession),
  logout: () => call('/auth/logout', 'POST').finally(() => { accessToken = null; }),
  logoutAll: () => call('/auth/logout-all', 'POST').finally(() => { accessToken = null; }),
  changePassword: (currentPassword, newPassword) => call('/auth/change-password', 'POST', { currentPassword, newPassword }).finally(() => { accessToken = null; }),
  // app
  config: () => call('/config'),
  papers: () => call('/papers'),
  paper: (id) => call(`/papers/${id}`),
  deletePaper: (id) => call(`/papers/${id}`, 'DELETE'),
  generate: (req, onProgress) => call('/papers/generate', 'POST', req).then((r) => api.waitJob(r.jobId, onProgress)),
  save: (id, paper, label) => call(`/papers/${id}`, 'PUT', { paper, label }),
  approve: (id, approved) => call(`/papers/${id}/approve`, 'POST', { approved }),
  versions: (id) => call(`/papers/${id}/versions`),
  version: (id, n) => call(`/papers/${id}/versions/${n}`),
  restore: (id, n) => call(`/papers/${id}/versions/${n}/restore`, 'POST'),
  validate: (paper) => call('/validate', 'POST', paper),
  aiEdit: (body) => call('/ai/edit', 'POST', body),
  answerKey: (paper, onProgress) => call('/ai/answer-key', 'POST', paper).then((r) => api.waitJob(r.jobId, onProgress)),
  // Long AI tasks run on the server; this polls until they finish and reports progress messages.
  waitJob: async (jobId, onProgress) => {
    const start = Date.now();
    for (;;) {
      const j = await call(`/jobs/${jobId}`);
      if (j.message && onProgress) onProgress(j.message);
      if (j.status === 'DONE') return j.result;
      if (j.status === 'FAILED') throw new Error(j.error || 'The AI task failed.');
      if (Date.now() - start > 15 * 60 * 1000) throw new Error('This is taking too long. Please try again.');
      await new Promise((r) => setTimeout(r, 1500));
    }
  },
  materials: () => call('/materials'),
  upload: (file, subject) => {
    const f = new FormData();
    f.append('file', file);
    f.append('subject', subject || '');
    return raw('/materials', { method: 'POST', body: f }).then(handle);
  },
  deleteMaterial: (id) => call(`/materials/${id}`, 'DELETE'),
  bank: (q = '') => call(`/bank?q=${encodeURIComponent(q)}`),
  addToBank: (q) => call('/bank', 'POST', q),
  deleteBank: (id) => call(`/bank/${id}`, 'DELETE'),
  // Downloads need the Authorization header, so they are fetched and saved as a file.
  download: async (id, format, key) => {
    const r = await raw(`/papers/${id}/export?format=${format}&key=${key}`);
    if (!r.ok) await handle(r);
    const blob = await r.blob();
    const name = (r.headers.get('Content-Disposition') || '').match(/filename="(.+)"/)?.[1] || `paper.${format}`;
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = name;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  },
};
