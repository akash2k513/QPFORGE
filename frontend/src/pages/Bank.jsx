import React, { useEffect, useState } from 'react';
import { api } from '../api.js';

export default function Bank() {
  const [items, setItems] = useState(null);
  const [q, setQ] = useState('');
  const load = () => api.bank(q).then(setItems);
  useEffect(() => { const t = setTimeout(load, 250); return () => clearTimeout(t); }, [q]);
  const remove = async (id) => { await api.deleteBank(id); load(); };

  return (
    <div className="page narrow stack">
      <div className="row sp"><h2>Question bank</h2><input style={{ maxWidth: 280 }} placeholder="Search by text, subject or unit" value={q} onChange={(e) => setQ(e.target.value)} /></div>
      {items === null && <span className="spinner" />}
      {items?.length === 0 && <div className="card empty">Nothing saved yet. In the editor, choose “Save to bank” on any question you want to reuse.</div>}
      {items?.map((b) => (
        <div className="card" key={b.id}>
          <div>{b.text}</div>
          {b.answer && <div className="muted small" style={{ marginTop: 6 }}>Answer: {b.answer}</div>}
          <div className="row sp" style={{ marginTop: 10 }}>
            <div className="row" style={{ gap: 6 }}>
              <span className="chip">{b.marks} marks</span><span className="chip">{b.type}</span>
              {b.difficulty && <span className="chip warn">{b.difficulty}</span>}
              {b.subject && <span className="chip src">{b.subject}</span>}{b.unit && <span className="chip src">{b.unit}</span>}
            </div>
            <button className="btn sm danger" onClick={() => remove(b.id)}>Remove</button>
          </div>
        </div>
      ))}
    </div>
  );
}
