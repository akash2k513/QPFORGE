import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { api } from '../api.js';

const BOARDS = ['CBSE', 'ICSE', 'State Board', 'Other'];
const UNIS = ['Anna University', 'Deemed University', 'Autonomous College', 'Other'];
export const TYPES = ['MCQ', 'SHORT', 'LONG', 'NUMERICAL', 'TRUE_FALSE', 'FILL_BLANK', 'ANALYTICAL'];
export const BLOOM = ['Remember', 'Understand', 'Apply', 'Analyze', 'Evaluate', 'Create'];
const STEPS = ['Curriculum', 'Learning materials', 'Paper structure', 'Generate'];
const PRESETS = [
  { name: 'CBSE style · 80 marks', max: 80, dur: 180, sections: [
    { title: 'Section A', type: 'MCQ', count: 20, attempt: 20, marks: 1, difficulty: 'Easy' },
    { title: 'Section B', type: 'SHORT', count: 6, attempt: 6, marks: 2, difficulty: 'Easy' },
    { title: 'Section C', type: 'SHORT', count: 7, attempt: 7, marks: 3, difficulty: 'Medium' },
    { title: 'Section D', type: 'LONG', count: 3, attempt: 3, marks: 5, difficulty: 'Medium' },
    { title: 'Section E', type: 'ANALYTICAL', count: 3, attempt: 3, marks: 4, difficulty: 'Hard' }] },
  { name: 'Unit test · 25 marks', max: 25, dur: 60, sections: [
    { title: 'Section A', type: 'MCQ', count: 5, attempt: 5, marks: 1, difficulty: 'Easy' },
    { title: 'Section B', type: 'SHORT', count: 5, attempt: 4, marks: 2, difficulty: 'Medium' },
    { title: 'Section C', type: 'LONG', count: 3, attempt: 3, marks: 4, difficulty: 'Medium' }] },
  { name: 'University · 100 marks', max: 100, dur: 180, sections: [
    { title: 'Part A', type: 'SHORT', count: 10, attempt: 10, marks: 2, difficulty: 'Easy' },
    { title: 'Part B', type: 'LONG', count: 10, attempt: 5, marks: 13, difficulty: 'Medium' },
    { title: 'Part C', type: 'ANALYTICAL', count: 2, attempt: 1, marks: 15, difficulty: 'Hard' }] },
];

const Field = ({ label, children }) => <div><label>{label}</label>{children}</div>;

export default function Wizard() {
  const nav = useNavigate();
  const [step, setStep] = useState(0);
  const [mats, setMats] = useState([]);
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState('');
  const [progress, setProgress] = useState('');
  const [s, setS] = useState({
    audience: 'SCHOOL', board: 'CBSE', cls: '10', regulation: '2021', degree: 'B.E.', dept: 'CSE', sem: '4',
    academicYear: '2026-27', subject: '', subjectCode: '', syllabus: '', institution: '', examName: 'Term Examination',
    date: '', duration: 180, maxMarks: 100, instructions: 'All questions are compulsory unless a choice is given.\nWrite neatly and show your working.',
    notes: '', bloom: ['Remember', 'Understand', 'Apply'],
    units: [{ name: 'Unit 1', pct: 50 }, { name: 'Unit 2', pct: 50 }],
    sections: [
      { title: 'Section A', type: 'MCQ', count: 20, attempt: 20, marks: 1, difficulty: 'Easy' },
      { title: 'Section B', type: 'SHORT', count: 7, attempt: 5, marks: 4, difficulty: 'Medium' },
      { title: 'Section C', type: 'LONG', count: 6, attempt: 4, marks: 10, difficulty: 'Hard' },
    ],
    materialIds: [],
  });
  const set = (k, v) => setS((p) => ({ ...p, [k]: v }));
  const school = s.audience === 'SCHOOL';
  const loadMats = () => api.materials().then(setMats).catch(() => {});
  useEffect(() => { loadMats(); }, []);

  const shown = s.sections.reduce((a, x) => a + +x.count, 0);
  const obtainable = s.sections.reduce((a, x) => a + Math.min(+x.attempt, +x.count) * +x.marks, 0);
  const pct = s.units.reduce((a, u) => a + +u.pct, 0);
  const badAttempt = s.sections.some((x) => +x.attempt > +x.count || +x.attempt < 1);
  const structureOk = obtainable === +s.maxMarks && pct === 100 && !badAttempt;

  const applyPreset = (p) => setS((prev) => ({ ...prev, maxMarks: p.max, duration: p.dur, sections: p.sections.map((x) => ({ ...x })) }));
  const upd = (key, i, patch) => set(key, s[key].map((x, j) => (j === i ? { ...x, ...patch } : x)));

  const upload = async (e) => {
    const f = e.target.files[0]; if (!f) return;
    setBusy(true); setErr('');
    try { const m = await api.upload(f, s.subject); await loadMats(); set('materialIds', [...s.materialIds, m.id]); }
    catch (x) { setErr(x.message); } finally { setBusy(false); e.target.value = ''; }
  };

  const generate = async () => {
    setBusy(true); setErr('');
    const classOrSemester = school ? `Class ${s.cls}` : `${s.degree} ${s.dept} \u2013 Semester ${s.sem}`;
    const notes = [s.syllabus && `Syllabus: ${s.syllabus}`, !school && `Regulation: ${s.regulation}`, s.notes].filter(Boolean).join('\n');
    try {
      const r = await api.generate({
        header: { institution: s.institution, examName: s.examName, subject: s.subject, subjectCode: s.subjectCode, classOrSemester,
          academicYear: s.academicYear, date: s.date, durationMinutes: +s.duration, maxMarks: +s.maxMarks, instructions: s.instructions,
          audience: s.audience, boardOrUniversity: s.board },
        sections: s.sections.map((x) => ({ ...x, count: +x.count, attempt: +x.attempt, marks: +x.marks })),
        weightage: Object.fromEntries(s.units.map((u) => [u.name, +u.pct])),
        materialIds: s.materialIds, bloomLevels: s.bloom, notes,
      }, setProgress);
      nav(`/papers/${r.id}`);
    } catch (x) { setErr(x.message); setBusy(false); }
  };

  const canNext = [!!s.subject.trim(), true, structureOk, true][step];

  return (
    <div className="page narrow">
      <h1>New question paper</h1>
      <div className="steps">{STEPS.map((t, i) => <div key={t} className={`step ${i === step ? 'on' : i < step ? 'done' : ''}`}><b>{i < step ? '\u2713' : i + 1}</b>{t}</div>)}</div>

      {step === 0 && (
        <div className="card stack">
          <div className="seg" role="group" aria-label="I am a">
            <button className={school ? 'on' : ''} onClick={() => { set('audience', 'SCHOOL'); set('board', 'CBSE'); }}>School teacher</button>
            <button className={!school ? 'on' : ''} onClick={() => { set('audience', 'COLLEGE'); set('board', 'Anna University'); }}>College professor</button>
          </div>
          <div className="grid">
            <Field label={school ? 'Board' : 'University / institution type'}>
              <select value={s.board} onChange={(e) => set('board', e.target.value)}>{(school ? BOARDS : UNIS).map((b) => <option key={b}>{b}</option>)}</select>
            </Field>
            {school ? <Field label="Class"><input value={s.cls} onChange={(e) => set('cls', e.target.value)} /></Field> : <>
              <Field label="Regulation"><input value={s.regulation} onChange={(e) => set('regulation', e.target.value)} /></Field>
              <Field label="Degree"><input value={s.degree} onChange={(e) => set('degree', e.target.value)} /></Field>
              <Field label="Department"><input value={s.dept} onChange={(e) => set('dept', e.target.value)} /></Field>
              <Field label="Semester"><input value={s.sem} onChange={(e) => set('sem', e.target.value)} /></Field></>}
            <Field label="Subject"><input value={s.subject} onChange={(e) => set('subject', e.target.value)} placeholder="e.g. Physics" /></Field>
            <Field label="Subject code"><input value={s.subjectCode} onChange={(e) => set('subjectCode', e.target.value)} /></Field>
            <Field label="Academic year"><input value={s.academicYear} onChange={(e) => set('academicYear', e.target.value)} /></Field>
          </div>
          <Field label="Syllabus (paste topics, or leave blank and upload it next)"><textarea value={s.syllabus} onChange={(e) => set('syllabus', e.target.value)} /></Field>
          <div>
            <label>Units / chapters and their weightage (%)</label>
            <table className="t"><tbody>
              {s.units.map((u, i) => (
                <tr key={i}>
                  <td><input aria-label="Unit name" value={u.name} onChange={(e) => upd('units', i, { name: e.target.value })} /></td>
                  <td style={{ width: 90 }}><input aria-label="Weightage" type="number" value={u.pct} onChange={(e) => upd('units', i, { pct: e.target.value })} /></td>
                  <td style={{ width: 70 }}><button className="btn sm danger" onClick={() => set('units', s.units.filter((_, j) => j !== i))}>Remove</button></td>
                </tr>))}
            </tbody></table>
            <div className="row sp" style={{ marginTop: 8 }}>
              <button className="btn sm" onClick={() => set('units', [...s.units, { name: `Unit ${s.units.length + 1}`, pct: 0 }])}>Add unit</button>
              <span className={`chip ${pct === 100 ? 'ok' : 'bad'}`}>Total {pct}%</span>
            </div>
          </div>
        </div>
      )}

      {step === 1 && (
        <div className="card stack">
          <p className="muted" style={{ margin: 0 }}>Questions are built from the files you tick below. Add textbooks, notes, the syllabus or earlier papers (PDF or text).</p>
          <div className="row"><input type="file" accept=".pdf,.txt,.md" onChange={upload} disabled={busy} />{busy && <span className="spinner" />}</div>
          {mats.length === 0 && <div className="empty">No materials yet. You can still continue and generate from the syllabus alone.</div>}
          {mats.map((m) => (
            <label key={m.id} className="row" style={{ cursor: 'pointer', margin: 0, color: 'var(--ink)' }}>
              <input type="checkbox" style={{ width: 'auto' }} checked={s.materialIds.includes(m.id)}
                onChange={(e) => set('materialIds', e.target.checked ? [...s.materialIds, m.id] : s.materialIds.filter((i) => i !== m.id))} />
              <b>{m.name}</b><span className="muted small">{Math.round(m.chars / 1000)}k characters</span>
            </label>))}
        </div>
      )}

      {step === 2 && (
        <div className="stack">
          <div className="card stack">
            <div className="grid">
              <Field label="Institution name"><input value={s.institution} onChange={(e) => set('institution', e.target.value)} /></Field>
              <Field label="Examination name"><input value={s.examName} onChange={(e) => set('examName', e.target.value)} /></Field>
              <Field label="Date"><input type="date" value={s.date} onChange={(e) => set('date', e.target.value)} /></Field>
              <Field label="Duration (minutes)"><input type="number" value={s.duration} onChange={(e) => set('duration', e.target.value)} /></Field>
              <Field label="Maximum marks"><input type="number" value={s.maxMarks} onChange={(e) => set('maxMarks', e.target.value)} /></Field>
            </div>
            <Field label="General instructions"><textarea value={s.instructions} onChange={(e) => set('instructions', e.target.value)} /></Field>
          </div>
          <div className="card stack">
            <h3>Sections</h3>
            <div className="presets"><span className="small muted">Start from a template:</span>{PRESETS.map((p) => <button key={p.name} type="button" className="btn sm" onClick={() => applyPreset(p)}>{p.name}</button>)}</div>
            <div style={{ overflowX: 'auto' }}>
              <table className="t"><thead><tr><th>Title</th><th>Type</th><th>Shown</th><th>Answer</th><th>Marks each</th><th>Difficulty</th><th /></tr></thead><tbody>
                {s.sections.map((x, i) => (
                  <tr key={i}>
                    <td><input aria-label="Section title" value={x.title} onChange={(e) => upd('sections', i, { title: e.target.value })} /></td>
                    <td><select aria-label="Question type" value={x.type} onChange={(e) => upd('sections', i, { type: e.target.value })}>{TYPES.map((t) => <option key={t}>{t}</option>)}</select></td>
                    <td><input aria-label="Questions shown" type="number" min="1" value={x.count} onChange={(e) => upd('sections', i, { count: e.target.value })} /></td>
                    <td><input aria-label="Questions to answer" type="number" min="1" value={x.attempt} onChange={(e) => upd('sections', i, { attempt: e.target.value })} /></td>
                    <td><input aria-label="Marks each" type="number" min="1" value={x.marks} onChange={(e) => upd('sections', i, { marks: e.target.value })} /></td>
                    <td><select aria-label="Difficulty" value={x.difficulty} onChange={(e) => upd('sections', i, { difficulty: e.target.value })}>{['Easy', 'Medium', 'Hard'].map((d) => <option key={d}>{d}</option>)}</select></td>
                    <td><button className="btn sm danger" onClick={() => set('sections', s.sections.filter((_, j) => j !== i))}>Remove</button></td>
                  </tr>))}
              </tbody></table>
            </div>
            <div className="row sp">
              <button className="btn sm" onClick={() => set('sections', [...s.sections, { title: `Section ${String.fromCharCode(65 + s.sections.length)}`, type: 'SHORT', count: 5, attempt: 5, marks: 2, difficulty: 'Medium' }])}>Add section</button>
              <span className="muted small">“Shown” is printed on the paper; “Answer” is how many a student attempts.</span>
            </div>
            <div className={`callout ${structureOk ? 'ok' : 'bad'}`}>
              <div className="math">{shown} questions shown · {obtainable} marks obtainable</div>
              {structureOk ? `Matches the maximum of ${s.maxMarks} marks.`
                : badAttempt ? 'A section asks students to answer more questions than are shown, or fewer than one.'
                : pct !== 100 ? 'Unit weightage must add up to 100%.'
                : `Students can score ${obtainable} marks, but maximum marks is ${s.maxMarks}. Adjust the sections or the maximum.`}
              {!structureOk && !badAttempt && pct === 100 && <div><button className="btn sm" style={{ marginTop: 8 }} onClick={() => set('maxMarks', obtainable)}>Set maximum marks to {obtainable}</button></div>}
            </div>
          </div>
          <div className="card stack">
            <div><label>Bloom’s taxonomy levels to cover</label>
              <div className="row">{BLOOM.map((b) => (
                <label key={b} className="row" style={{ gap: 6, color: 'var(--ink)', margin: 0 }}>
                  <input type="checkbox" style={{ width: 'auto' }} checked={s.bloom.includes(b)} onChange={(e) => set('bloom', e.target.checked ? [...s.bloom, b] : s.bloom.filter((x) => x !== b))} />{b}</label>))}</div></div>
            <Field label="Anything else the AI should know (optional)"><textarea value={s.notes} onChange={(e) => set('notes', e.target.value)} placeholder="e.g. Include one numerical in every 10-mark question." /></Field>
          </div>
        </div>
      )}

      {step === 3 && (
        <div className="card stack">
          <h2>Ready to generate</h2>
          <p style={{ margin: 0 }}><b>{s.subject}</b> · {school ? `${s.board}, Class ${s.cls}` : `${s.board}, ${s.degree} ${s.dept}, Semester ${s.sem}`} · {s.maxMarks} marks · {s.duration} minutes</p>
          <p className="muted" style={{ margin: 0 }}>{s.sections.length} sections, {shown} questions, built from {s.materialIds.length ? `${s.materialIds.length} selected file(s)` : 'the syllabus and subject knowledge'}. You can edit everything afterwards.</p>
          <div><button className="btn primary" disabled={busy} onClick={generate}>{busy ? 'Generating…' : 'Generate question paper'}</button> {busy && <span className="spinner" />}</div>
          {busy && <div className="stack"><div className="progress"><i /></div><div className="small">{progress || 'Starting\u2026'}</div><div className="muted small">Keep this tab open. A full paper usually takes 1\u20133 minutes.</div></div>}
        </div>
      )}

      {err && <div className="callout bad" style={{ marginTop: 12 }}>{err}</div>}
      <div className="row sp" style={{ marginTop: 16 }}>
        <button className="btn" disabled={step === 0 || busy} onClick={() => setStep(step - 1)}>Back</button>
        {step < 3 && <div className="row">
          {!canNext && <span className="small muted">{step === 0 ? 'Enter the subject to continue.' : 'Fix the marks check above to continue.'}</span>}
          <button className="btn primary" disabled={!canNext} onClick={() => setStep(step + 1)}>Continue</button>
        </div>}
      </div>
    </div>
  );
}
