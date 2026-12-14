import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';

export default function Dashboard() {
  const [papers, setPapers] = useState(null);
  const [ai, setAi] = useState(true);
  useEffect(() => { api.papers().then(setPapers).catch(() => setPapers([])); api.config().then((c) => setAi(c.aiEnabled)).catch(() => {}); }, []);

  return (
    <div className="page">
      <div className="hero">
        <div className="stack">
          <h1>Question papers that come from your own material</h1>
          <div className="flow"><span>Select curriculum</span><span>Add materials</span><span>Configure paper</span><span>Generate</span><span>Review</span><span>Edit</span><span>Approve</span><span>Download</span></div>
        </div>
        <Link to="/new" className="btn primary">Start a paper</Link>
      </div>
      {!ai && <div className="callout info" style={{ marginBottom: 16 }}>No AI key is set, so QPForge creates sample questions from your uploads. Set <b>GEMINI_API_KEY</b> on the backend for full generation, the assistant and answer keys.</div>}
      <h2 style={{ marginBottom: 12 }}>My papers</h2>
      {papers === null && <span className="spinner" />}
      {papers && papers.length === 0 && <div className="card empty">No papers yet. Pick a curriculum and upload a textbook to create your first one.</div>}
      <div className="papers">
        {papers?.map((p) => (
          <Link key={p.id} to={`/papers/${p.id}`} className="item">
            <div><b>{p.title}</b><div className="muted small">Version {p.version} · updated {new Date(p.updatedAt).toLocaleString()}</div></div>
            <div className="row">
              <span className={`chip ${p.status === 'APPROVED' ? 'ok' : 'warn'}`}>{p.status === 'APPROVED' ? 'Approved' : 'Draft'}</span>
              <button className="btn sm danger" onClick={async (e) => { e.preventDefault(); if (window.confirm('Delete this paper and its history?')) { await api.deletePaper(p.id); setPapers(papers.filter((x) => x.id !== p.id)); } }}>Delete</button>
            </div>
          </Link>
        ))}
      </div>
    </div>
  );
}
