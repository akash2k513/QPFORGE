import React from 'react';
import { Link } from 'react-router-dom';

const FEATURES = [
  ['Built from your material', 'Upload textbooks, notes and old papers. Every question can point back to its source file and page.'],
  ['Marks that always add up', 'QPForge separates questions shown from questions answered, and checks the total before you can approve.'],
  ['Edit with plain English', '“Make Question 8 easier.” Only that question changes, and you decide whether to keep it.'],
  ['Answer key included', 'Correct answers, step-by-step working and mark-by-mark rubrics for every question.'],
  ['School and college ready', 'CBSE, ICSE, state boards, Anna University, autonomous colleges and more.'],
  ['Print-ready downloads', 'Approved papers download as a formatted PDF or Word file with page numbers.'],
];
const STEPS = ['Choose curriculum', 'Add your materials', 'Set the paper pattern', 'Generate with AI', 'Review and edit', 'Approve and download'];

export default function Landing() {
  return (
    <div>
      <section className="land-hero">
        <div className="page">
          <span className="chip">For school teachers and college professors</span>
          <h1>Question papers from your own textbooks, checked and ready to print</h1>
          <p className="lead">QPForge writes a complete paper from the material you upload, verifies the marks, and lets you edit every question before you approve it.</p>
          <div className="row" style={{ marginTop: 20 }}>
            <Link to="/register" className="btn primary big">Create a free account</Link>
            <Link to="/login" className="btn big">Sign in</Link>
          </div>
        </div>
      </section>
      <section className="page">
        <h2 style={{ marginBottom: 16 }}>Why teachers use it</h2>
        <div className="grid feat">
          {FEATURES.map(([t, d]) => <div className="card" key={t}><h3>{t}</h3><p className="muted" style={{ margin: '6px 0 0' }}>{d}</p></div>)}
        </div>
        <h2 style={{ margin: '36px 0 16px' }}>How it works</h2>
        <ol className="how">{STEPS.map((s) => <li key={s}>{s}</li>)}</ol>
      </section>
      <footer className="foot">QPForge · You stay in control: nothing is final until you approve it.</footer>
    </div>
  );
}
