import React, { useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth.jsx';

export default function AuthPage({ mode }) {
  const { user, login, register } = useAuth();
  const nav = useNavigate();
  const loc = useLocation();
  const signup = mode === 'register';
  const [f, setF] = useState({ name: '', email: '', password: '' });
  const [err, setErr] = useState('');
  const [busy, setBusy] = useState(false);
  const [show, setShow] = useState(false);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });

  if (user) return <Navigate to={loc.state?.from || '/'} replace />;

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true); setErr('');
    try {
      if (signup) await register(f.name, f.email, f.password); else await login(f.email, f.password);
      nav(loc.state?.from || '/', { replace: true });
    } catch (x) { setErr(x.message); } finally { setBusy(false); }
  };

  return (
    <div className="page auth">
      <div className="auth-side">
        <h1>{signup ? 'Set up your workspace' : 'Welcome back'}</h1>
        <ul>
          <li>Papers built from your own textbooks and notes</li>
          <li>Marks checked automatically before you approve</li>
          <li>Your papers and files stay private to your account</li>
        </ul>
      </div>
      <form className="card stack" onSubmit={submit}>
        <h2>{signup ? 'Create your account' : 'Sign in'}</h2>
        {signup && <div><label htmlFor="name">Full name</label><input id="name" required maxLength={80} autoComplete="name" value={f.name} onChange={set('name')} /></div>}
        <div><label htmlFor="email">Email</label><input id="email" type="email" required autoComplete="email" value={f.email} onChange={set('email')} /></div>
        <div><label htmlFor="password">Password</label>
          <div className="row" style={{ flexWrap: 'nowrap' }}>
            <input id="password" type={show ? 'text' : 'password'} required minLength={signup ? 10 : 1} maxLength={128} autoComplete={signup ? 'new-password' : 'current-password'} value={f.password} onChange={set('password')} />
            <button type="button" className="btn sm" onClick={() => setShow(!show)} aria-pressed={show}>{show ? 'Hide' : 'Show'}</button>
          </div>
          {signup && <div className="small muted" style={{ marginTop: 4 }}>At least 10 characters, with letters and a number.</div>}</div>
        {err && <div className="callout bad" role="alert">{err}</div>}
        <button className="btn primary big" disabled={busy}>{busy ? 'Please wait…' : signup ? 'Create account' : 'Sign in'}</button>
        <div className="small muted" style={{ textAlign: 'center' }}>
          {signup ? <>Already have an account? <Link to="/login">Sign in</Link></> : <>New to QPForge? <Link to="/register">Create an account</Link></>}
        </div>
      </form>
    </div>
  );
}
