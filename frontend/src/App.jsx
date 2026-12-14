import React from 'react';
import { Navigate, NavLink, Link, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth.jsx';
import AuthPage from './pages/AuthPage.jsx';
import Account from './pages/Account.jsx';
import Dashboard from './pages/Dashboard.jsx';
import Wizard from './pages/Wizard.jsx';
import Editor from './pages/Editor.jsx';
import Bank from './pages/Bank.jsx';
import Landing from './pages/Landing.jsx';

function Home() {
  const { user, ready } = useAuth();
  if (!ready) return <div className="page"><span className="spinner" /></div>;
  return user ? <Dashboard /> : <Landing />;
}

function Protected({ children }) {
  const { user, ready } = useAuth();
  const loc = useLocation();
  if (!ready) return <div className="page"><span className="spinner" /></div>;
  if (!user) return <Navigate to="/login" state={{ from: loc.pathname }} replace />;
  return children;
}

export default function App() {
  const { user, logout } = useAuth();
  return (
    <>
      <nav className="nav">
        <Link to="/" className="logo">QP<b>Forge</b></Link>
        {user && <>
          <NavLink to="/" end className="link">My papers</NavLink>
          <NavLink to="/bank" className="link">Question bank</NavLink>
          <span className="sp" />
          <NavLink to="/account" className="link">{user.name}</NavLink>
          <button className="btn sm" onClick={logout}>Sign out</button>
          <Link to="/new" className="btn primary">New question paper</Link>
        </>}
        {!user && <><span className="sp" /><Link to="/login" className="link">Sign in</Link><Link to="/register" className="btn primary">Get started</Link></>}
      </nav>
      <Routes>
        <Route path="/login" element={<AuthPage mode="login" />} />
        <Route path="/register" element={<AuthPage mode="register" />} />
        <Route path="/" element={<Home />} />
        <Route path="/new" element={<Protected><Wizard /></Protected>} />
        <Route path="/papers/:id" element={<Protected><Editor /></Protected>} />
        <Route path="/bank" element={<Protected><Bank /></Protected>} />
        <Route path="/account" element={<Protected><Account /></Protected>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </>
  );
}
