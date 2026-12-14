import React, { useState } from 'react';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';

export default function Account() {
  const { user, logoutAll, passwordChanged } = useAuth();
  const [cur, setCur] = useState('');
  const [next, setNext] = useState('');
  const [msg, setMsg] = useState(null);

  const change = async (e) => {
    e.preventDefault(); setMsg(null);
    try { await api.changePassword(cur, next); passwordChanged(); }
    catch (x) { setMsg(x.message); }
  };

  return (
    <div className="page narrow stack">
      <h2>Account</h2>
      <div className="card"><b>{user.name}</b><div className="muted">{user.email}</div></div>
      <form className="card stack" onSubmit={change}>
        <h3>Change password</h3>
        <div><label htmlFor="cur">Current password</label><input id="cur" type="password" required autoComplete="current-password" value={cur} onChange={(e) => setCur(e.target.value)} /></div>
        <div><label htmlFor="new">New password</label><input id="new" type="password" required minLength={10} maxLength={128} autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)} />
          <div className="small muted" style={{ marginTop: 4 }}>At least 10 characters, with letters and a number. You will be signed out everywhere afterwards.</div></div>
        {msg && <div className="callout bad" role="alert">{msg}</div>}
        <div><button className="btn primary">Update password</button></div>
      </form>
      <div className="card row sp">
        <div><h3>Sign out everywhere</h3><div className="muted small">Ends your session on every device and browser.</div></div>
        <button className="btn danger" onClick={logoutAll}>Sign out all devices</button>
      </div>
    </div>
  );
}
