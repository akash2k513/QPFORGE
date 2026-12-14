import React, { useEffect, useMemo, useRef, useState } from 'react';
import { useParams } from 'react-router-dom';
import { api } from '../api.js';
import { TYPES, BLOOM } from './Wizard.jsx';

const rid = () => Math.random().toString(36).slice(2, 10);
const DIFF_COLOR = { Easy: '#16895E', Medium: '#E9822B', Hard: '#C93640', Unspecified: '#9AA3B8' };

function flat(doc) { return doc.sections.flatMap((s) => s.questions); }

export default function Editor() {
  const { id } = useParams();
  const [meta, setMeta] = useState(null);
  const [doc, setDoc] = useState(null);
  const [saved, setSaved] = useState('');
  const [report, setReport] = useState(null);
  const [tab, setTab] = useState('checks');
  const [sel, setSel] = useState(null);       // selected question id
  const [secSel, setSecSel] = useState(null); // section chosen for "add with AI"
  const [instruction, setInstruction] = useState('');
  const [proposal, setProposal] = useState(null);
  const [versions, setVersions] = useState([]);
  const [cmp, setCmp] = useState(null);
  const [busy, setBusy] = useState('');
  const [toast, setToast] = useState(null);
  const [flash, setFlash] = useState(null);
  const [showHead, setShowHead] = useState(false);
  const [keyMsg, setKeyMsg] = useState('');
  const [aiOn, setAiOn] = useState(true);
  const timer = useRef();

  const say = (msg, err = false) => { setToast({ msg, err }); clearTimeout(timer.current); timer.current = setTimeout(() => setToast(null), 4000); };
  const load = async () => {
    const r = await api.paper(id);
    setMeta(r); setDoc(r.paper); setSaved(JSON.stringify(r.paper));
    api.versions(id).then(setVersions);
  };
  useEffect(() => { load().catch((e) => say(e.message, true)); api.config().then((c) => setAiOn(c.aiEnabled)).catch(() => {}); }, [id]);

  useEffect(() => {
    if (!doc) return;
    const t = setTimeout(() => api.validate(doc).then(setReport).catch(() => {}), 350);
    return () => clearTimeout(t);
  }, [doc]);

  const dirty = doc && JSON.stringify(doc) !== saved;
  useEffect(() => {
    const h = (e) => { if (dirty) { e.preventDefault(); e.returnValue = ''; } };
    window.addEventListener('beforeunload', h);
    return () => window.removeEventListener('beforeunload', h);
  }, [dirty]);
  useEffect(() => {
    const k = (e) => { if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 's') { e.preventDefault(); if (dirty) save(); } };
    window.addEventListener('keydown', k);
    return () => window.removeEventListener('keydown', k);
  });
  const numbering = useMemo(() => { let n = 0; const m = {}; doc?.sections.forEach((s) => s.questions.forEach((q) => { m[q.id] = ++n; })); return m; }, [doc]);

  const edit = (fn) => setDoc((d) => { const c = structuredClone(d); fn(c); return c; });
  const setQ = (qid, patch) => edit((d) => { d.sections.forEach((s) => s.questions.forEach((q) => { if (q.id === qid) Object.assign(q, patch); })); });
  const setS = (sid, patch) => edit((d) => { Object.assign(d.sections.find((s) => s.id === sid), patch); });
  const setH = (patch) => edit((d) => { Object.assign(d.header, patch); });
  const move = (arr, i, dir) => { const j = i + dir; if (j < 0 || j >= arr.length) return; [arr[i], arr[j]] = [arr[j], arr[i]]; };

  const save = async (label) => {
    setBusy('save');
    try { const r = await api.save(id, doc, label); setMeta(r); setSaved(JSON.stringify(r.paper)); api.versions(id).then(setVersions); say('Saved'); return true; }
    catch (e) { say(e.message, true); return false; } finally { setBusy(''); }
  };
  const approve = async (on) => {
    if (on && dirty && !(await save('Before approval'))) return;
    setBusy('approve');
    try { setMeta(await api.approve(id, on)); say(on ? 'Approved' : 'Back to draft'); } catch (e) { say(e.message, true); } finally { setBusy(''); }
  };
  const runAssistant = async () => {
    if (!instruction.trim()) return;
    setBusy('ai'); setProposal(null);
    try {
      const r = await api.aiEdit({ paper: doc, instruction, questionId: sel, sectionId: secSel || doc.sections.find((s) => s.questions.some((q) => q.id === sel))?.id });
      setProposal(r);
    } catch (e) { say(e.message, true); } finally { setBusy(''); }
  };
  const accept = () => { setDoc(proposal.paper); setFlash(proposal.changedQuestionId); setTimeout(() => setFlash(null), 1800); setProposal(null); setInstruction(''); say('Change applied. Save when you are happy.'); };
  const makeKey = async () => {
    setBusy('key'); setKeyMsg('Starting\u2026');
    try { setDoc(await api.answerKey(doc, setKeyMsg)); say('Answer key and marking scheme added to every question'); } catch (e) { say(e.message, true); } finally { setBusy(''); }
  };
  const toBank = async (q) => {
    try { await api.addToBank({ text: q.text, type: q.type, marks: q.marks, difficulty: q.difficulty, bloom: q.bloom, subject: doc.header.subject, unit: q.unit, answer: q.answer }); say('Saved to question bank'); }
    catch (e) { say(e.message, true); }
  };
  const openCompare = async (n) => setCmp({ number: n, doc: await api.version(id, n) });
  const restore = async (n) => {
    if (!window.confirm(`Restore version ${n}? Your current draft is kept in version history.`)) return;
    if (dirty) await save('Before restore');
    try { const r = await api.restore(id, n); setMeta(r); setDoc(r.paper); setSaved(JSON.stringify(r.paper)); setCmp(null); api.versions(id).then(setVersions); say(`Restored version ${n}`); }
    catch (e) { say(e.message, true); }
  };

  if (!doc) return <div className="page"><span className="spinner" /></div>;
  const approved = meta.status === 'APPROVED' && !dirty;
  const h = doc.header;
  const hasKey = flat(doc).some((q) => q.answer);

  return (
    <div className="page">
      <div className="row sp" style={{ marginBottom: 16 }}>
        <div><h2>{meta.title}</h2><span className="muted small">Version {meta.version}{dirty ? ' · unsaved changes' : ''}</span></div>
        <div className="row">
          <span className={`chip ${meta.status === 'APPROVED' && !dirty ? 'ok' : 'warn'}`}>{approved ? 'Approved' : 'Draft'}</span>
          <button className="btn" disabled={!dirty || busy} onClick={() => save()}>{busy === 'save' ? 'Saving…' : 'Save version'}</button>
          <button className="btn ai" disabled={!!busy} onClick={makeKey}>{busy === 'key' ? keyMsg : hasKey ? 'Refresh answer key' : 'Generate answer key'}</button>
          {approved
            ? <><button className="btn" onClick={() => approve(false)}>Reopen for edits</button>
                <button className="btn primary" onClick={() => api.download(id, 'pdf', false).catch((e) => say(e.message, true))}>PDF</button>
                <button className="btn primary" onClick={() => api.download(id, 'docx', false).catch((e) => say(e.message, true))}>DOCX</button>
                {hasKey && <button className="btn" onClick={() => api.download(id, 'pdf', true).catch((e) => say(e.message, true))}>Answer key PDF</button>}</>
            : <button className="btn primary" disabled={!!busy || (report && !report.ok)} onClick={() => approve(true)} title={report && !report.ok ? 'Fix the checks first' : ''}>Approve paper</button>}
        </div>
      </div>

      <div className="editor">
        <div className="sheet">
          <div className="head">
            <div className="inst">{h.institution || 'Institution name'}</div>
            <div><b>{h.examName}</b></div>
            <div>{h.subject}{h.subjectCode && ` (${h.subjectCode})`} · {h.classOrSemester} · {h.academicYear}</div>
            <div className="muted small">{h.date || 'Date not set'} · {h.durationMinutes} minutes · Maximum marks {h.maxMarks}</div>
            <button className="btn sm" style={{ marginTop: 8 }} onClick={() => setShowHead(!showHead)}>{showHead ? 'Hide paper details' : 'Edit paper details'}</button>
          </div>
          {showHead && (
            <div className="grid" style={{ marginBottom: 16, textAlign: 'left' }}>
              {[['institution', 'Institution'], ['examName', 'Examination'], ['subject', 'Subject'], ['subjectCode', 'Subject code'], ['classOrSemester', 'Class / semester'], ['academicYear', 'Academic year'], ['date', 'Date'], ['durationMinutes', 'Duration (min)'], ['maxMarks', 'Maximum marks']].map(([k, l]) => (
                <div key={k}><label>{l}</label><input type={['durationMinutes', 'maxMarks'].includes(k) ? 'number' : k === 'date' ? 'date' : 'text'} value={h[k] ?? ''} onChange={(e) => setH({ [k]: ['durationMinutes', 'maxMarks'].includes(k) ? +e.target.value : e.target.value })} /></div>))}
              <div style={{ gridColumn: '1/-1' }}><label>General instructions</label><textarea value={h.instructions || ''} onChange={(e) => setH({ instructions: e.target.value })} /></div>
            </div>)}

          {doc.sections.map((s, si) => (
            <div className="sec" key={s.id}>
              <div className="sec-title">
                <input style={{ maxWidth: 200, fontWeight: 700 }} aria-label="Section title" value={s.title} onChange={(e) => setS(s.id, { title: e.target.value })} />
                <div className="row" style={{ gap: 6 }}>
                  <span className="small muted">Answer</span><input aria-label="Questions to answer" style={{ width: 60 }} type="number" min="1" value={s.attempt} onChange={(e) => setS(s.id, { attempt: +e.target.value })} />
                  <span className="small muted">of {s.questions.length} × </span><input aria-label="Marks each" style={{ width: 60 }} type="number" min="1" value={s.marksPerQuestion} onChange={(e) => setS(s.id, { marksPerQuestion: +e.target.value })} />
                  <span className="small muted">marks</span>
                  <button className="btn sm" onClick={() => edit((d) => move(d.sections, si, -1))}>↑</button>
                  <button className="btn sm" onClick={() => edit((d) => move(d.sections, si, 1))}>↓</button>
                  <button className="btn sm danger" onClick={() => window.confirm(`Delete ${s.title} and its questions?`) && edit((d) => d.sections.splice(si, 1))}>Delete section</button>
                </div>
              </div>
              <input style={{ marginTop: 8 }} aria-label="Section instructions" value={s.instructions || ''} onChange={(e) => setS(s.id, { instructions: e.target.value })} placeholder="Instruction shown under the section heading" />

              {s.questions.map((q, qi) => (
                <div key={q.id} className={`q ${sel === q.id ? 'sel' : ''} ${flash === q.id ? 'flash' : ''}`}>
                  <div className="num">{numbering[q.id]}.</div>
                  <div>
                    <textarea aria-label={`Question ${numbering[q.id]}`} value={q.text} onChange={(e) => setQ(q.id, { text: e.target.value })} />
                    {q.options?.length > 0 && q.options.map((o, oi) => (
                      <div key={oi} className="row" style={{ marginTop: 4, gap: 6 }}><span className="muted">({String.fromCharCode(97 + oi)})</span>
                        <input value={o} onChange={(e) => { const opts = [...q.options]; opts[oi] = e.target.value; setQ(q.id, { options: opts }); }} /></div>))}
                    <details className="more"><summary>{q.marks} marks · {q.difficulty} · {q.type}{q.bloom ? ` · ${q.bloom}` : ''}{q.unit ? ` · ${q.unit}` : ''} — edit details</summary><div className="meta">
                      <div><label>Type</label><select value={q.type} onChange={(e) => setQ(q.id, { type: e.target.value })}>{[...new Set([q.type, ...TYPES])].map((t) => <option key={t}>{t}</option>)}</select></div>
                      <div><label>Marks</label><input type="number" min="0" value={q.marks} onChange={(e) => setQ(q.id, { marks: +e.target.value })} /></div>
                      <div><label>Difficulty</label><select value={q.difficulty} onChange={(e) => setQ(q.id, { difficulty: e.target.value })}>{['Easy', 'Medium', 'Hard'].map((d) => <option key={d}>{d}</option>)}</select></div>
                      <div><label>Bloom level</label><select value={q.bloom || ''} onChange={(e) => setQ(q.id, { bloom: e.target.value })}><option value="" />{BLOOM.map((b) => <option key={b}>{b}</option>)}</select></div>
                      <div><label>Unit</label><input value={q.unit || ''} onChange={(e) => setQ(q.id, { unit: e.target.value })} /></div>
                    </div></details>
                    {(q.answer || q.explanation || q.rubric) && (
                      <details style={{ marginTop: 8 }}><summary className="small" style={{ cursor: 'pointer', color: 'var(--mint)', fontWeight: 600 }}>Answer and marking scheme</summary>
                        <label style={{ marginTop: 6 }}>Answer</label><textarea value={q.answer || ''} onChange={(e) => setQ(q.id, { answer: e.target.value })} />
                        <label>Explanation / working</label><textarea value={q.explanation || ''} onChange={(e) => setQ(q.id, { explanation: e.target.value })} />
                        <label>Marking rubric</label><textarea value={q.rubric || ''} onChange={(e) => setQ(q.id, { rubric: e.target.value })} />
                      </details>)}
                    <div className="acts">
                      {q.source && <span className="chip src" title="Where this question comes from">Source: {q.source}</span>}
                      <button className="btn sm" onClick={() => edit((d) => move(d.sections[si].questions, qi, -1))}>↑</button>
                      <button className="btn sm" onClick={() => edit((d) => move(d.sections[si].questions, qi, 1))}>↓</button>
                      <button className="btn sm ai" onClick={() => { setSel(q.id); setSecSel(null); setTab('assistant'); }}>Ask AI</button>
                      <button className="btn sm" onClick={() => toBank(q)}>Save to bank</button>
                      <button className="btn sm danger" onClick={() => edit((d) => d.sections[si].questions.splice(qi, 1))}>Delete</button>
                    </div>
                  </div>
                </div>))}

              <div className="row" style={{ marginTop: 10 }}>
                <button className="btn sm" onClick={() => edit((d) => d.sections[si].questions.push({ id: rid(), text: '', type: s.questions[0]?.type || 'SHORT', marks: s.marksPerQuestion, difficulty: 'Medium', bloom: '', unit: '', source: '', options: null, answer: '', explanation: '', rubric: '' }))}>Add question</button>
                <button className="btn sm ai" onClick={() => { setSel(null); setSecSel(s.id); setTab('assistant'); }}>Add with AI</button>
              </div>
            </div>))}
          <div style={{ marginTop: 24 }}><button className="btn" onClick={() => edit((d) => d.sections.push({ id: rid(), title: `Section ${String.fromCharCode(65 + d.sections.length)}`, instructions: 'Answer all questions.', marksPerQuestion: 1, attempt: 1, questions: [] }))}>Add section</button></div>
        </div>

        <div className="card rail">
          <div className="tabs">{[['checks', 'Checks'], ['assistant', 'AI assistant'], ['versions', 'Versions']].map(([k, l]) => <button key={k} className={tab === k ? 'on' : ''} onClick={() => setTab(k)}>{l}</button>)}</div>

          {tab === 'checks' && report && (
            <div className="stack">
              <div className={`callout ${report.ok ? 'ok' : 'bad'}`}>
                <div className="math">{report.obtainableMarks} / {report.maxMarks}</div>
                {report.displayedQuestions} questions shown · students can score {report.obtainableMarks} marks
              </div>
              {report.errors.map((e, i) => <div key={i} className="callout bad small">{e}</div>)}
              {report.warnings.map((e, i) => <div key={i} className="callout info small">{e}</div>)}
              {report.duplicates.map((e, i) => <div key={i} className="callout info small">{e}</div>)}
              {report.ok && !report.warnings.length && !report.duplicates.length && <div className="small muted">No problems found.</div>}
              <div><label>Marks by difficulty</label>
                <div className="bar">{Object.entries(report.marksByDifficulty).map(([k, v]) => <i key={k} title={`${k}: ${v}`} style={{ width: `${100 * v / Math.max(1, Object.values(report.marksByDifficulty).reduce((a, b) => a + b, 0))}%`, background: DIFF_COLOR[k] || '#9AA3B8' }} />)}</div>
                <div className="small muted" style={{ marginTop: 4 }}>{Object.entries(report.marksByDifficulty).map(([k, v]) => `${k} ${v}`).join(' · ')}</div></div>
              <div><label>Marks by unit</label>
                {Object.entries(report.marksByUnit).map(([k, v]) => <div key={k} className="row sp small"><span>{k}</span><b>{v}</b></div>)}</div>
            </div>)}

          {tab === 'assistant' && (
            <div className="stack">
              {!aiOn && <div className="callout info small">The AI assistant is switched off because no AI key is set on the server.</div>}
              <div className="small muted">{sel ? <>Working on <b>Question {numbering[sel]}</b>. Only this question will change.</> : secSel ? <>A new question will be added to <b>{doc.sections.find((s) => s.id === secSel)?.title}</b>.</> : 'Choose “Ask AI” on a question, or “Add with AI” on a section.'}</div>
              <textarea placeholder={'e.g. Replace this with a harder question from Unit 3.'} value={instruction} onChange={(e) => setInstruction(e.target.value)} />
              <button className="btn ai" disabled={!!busy || !instruction.trim() || (!sel && !secSel)} onClick={runAssistant}>{busy === 'ai' ? 'Thinking…' : 'Suggest a change'}</button>
              {proposal && (
                <div className="card stack" style={{ background: 'var(--ember-soft)', borderColor: '#f6cfa8' }}>
                  <div className="small"><b>{proposal.summary}</b></div>
                  <div className="small">{flat(proposal.paper).find((q) => q.id === proposal.changedQuestionId)?.text}</div>
                  <div className="row"><button className="btn primary sm" onClick={accept}>Use this</button><button className="btn sm" onClick={() => setProposal(null)}>Discard</button></div>
                </div>)}
              <div className="small muted">After every change, the Checks tab re-verifies marks, difficulty, units and duplicates. Nothing is final until you approve the paper.</div>
            </div>)}

          {tab === 'versions' && (
            <div className="stack">
              {versions.map((v) => (
                <div key={v.number} className="row sp small">
                  <div><b>Version {v.number}</b><div className="muted">{v.label} · {new Date(v.createdAt).toLocaleString()}</div></div>
                  {v.number !== meta.version && <div className="row" style={{ gap: 4 }}><button className="btn sm" onClick={() => openCompare(v.number)}>Compare</button><button className="btn sm" onClick={() => restore(v.number)}>Restore</button></div>}
                </div>))}
              {cmp && (() => {
                const old = new Map(flat(cmp.doc).map((q) => [q.id, q])); const cur = new Map(flat(doc).map((q) => [q.id, q]));
                const added = [...cur.values()].filter((q) => !old.has(q.id)); const removed = [...old.values()].filter((q) => !cur.has(q.id));
                const changed = [...cur.values()].filter((q) => old.has(q.id) && (old.get(q.id).text !== q.text || old.get(q.id).marks !== q.marks));
                return (
                  <div className="card stack small">
                    <b>Version {cmp.number} vs current draft</b>
                    <div><span className="chip ok">{added.length} added</span> <span className="chip bad">{removed.length} removed</span> <span className="chip warn">{changed.length} changed</span></div>
                    {removed.slice(0, 5).map((q) => <div key={q.id}>− {q.text.slice(0, 90)}</div>)}
                    {added.slice(0, 5).map((q) => <div key={q.id}>+ {q.text.slice(0, 90)}</div>)}
                    {changed.slice(0, 5).map((q) => <div key={q.id}>↻ {numbering[q.id]}. {q.text.slice(0, 90)}</div>)}
                  </div>);
              })()}
            </div>)}
        </div>
      </div>
      {toast && <div className={`toast ${toast.err ? 'err' : ''}`} role="status">{toast.msg}</div>}
    </div>
  );
}
