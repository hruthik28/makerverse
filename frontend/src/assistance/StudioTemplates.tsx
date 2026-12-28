import { useState } from 'react';
import { authClient } from '../api/authClient';

type Studio = 'PAPER' | 'BOOK' | 'BRICK';
type Template = { id: string; version: number; studio: Studio; label: string; requiredInputs: string[] };
type Suggestion = { outcome: 'UNSUPPORTED' | 'CONFIRM_REQUIRED' | 'CLARIFICATION_REQUIRED'; candidates: Template[] };

export default function StudioTemplates() {
  const [studio, setStudio] = useState<Studio>('PAPER');
  const [query, setQuery] = useState('');
  const [result, setResult] = useState<Suggestion | null>(null);
  const [selection, setSelection] = useState<Template | null>(null);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);

  async function search(browse: boolean) {
    setBusy(true); setResult(null); setSelection(null); setMessage('');
    try {
      const base = '/api/v1/studio-templates/' + studio;
      const response = browse
        ? { outcome: 'CLARIFICATION_REQUIRED' as const, candidates: await authClient.getAuthenticatedJson<Template[]>(base) }
        : await authClient.getAuthenticatedJson<Suggestion>(base + '/suggestions?query=' + encodeURIComponent(query));
      setResult(response);
    } catch {
      setMessage('Templates could not be loaded. Sign in and try again.');
    } finally { setBusy(false); }
  }

  return <main id="main-content" className="dashboard-main">
    <a href="#/projects">Back to projects</a>
    <h1>Studio template assistance</h1>
    <p>Browse supported choices or search by name. Suggestions never change a project.</p>
    <form onSubmit={event => { event.preventDefault(); void search(false); }}>
      <label>Studio <select value={studio} disabled={busy} onChange={event => {
        setStudio(event.target.value as Studio); setResult(null); setSelection(null); setMessage('');
      }}><option value="PAPER">Paper</option><option value="BOOK">Book</option><option value="BRICK">Brick</option></select></label>
      <label>Template name <input maxLength={120} value={query} onChange={event => setQuery(event.target.value)} /></label>
      <button type="submit" disabled={busy}>Suggest</button>
      <button type="button" disabled={busy} onClick={() => void search(true)}>Browse templates</button>
    </form>
    <p role="status">{message || (busy ? 'Loading templates…' : result?.outcome === 'UNSUPPORTED' ? 'No supported match.' : '')}</p>
    {result && <ul>{result.candidates.map(template => <li key={template.id}>
      <button type="button" onClick={() => { setSelection(template); setMessage(''); }}>
        {template.label} (version {template.version})
      </button>
    </li>)}</ul>}
    {selection && <section aria-label="Confirm template">
      <h2>{selection.label}</h2>
      <p>Required inputs: {selection.requiredInputs.join(', ')}.</p>
      <p>Enter and validate all required inputs in the studio before saving.</p>
      <button type="button" onClick={() => { setMessage('Template selection confirmed. No project was changed.'); setSelection(null); }}>
        Confirm template selection
      </button>
      <button type="button" onClick={() => setSelection(null)}>Cancel</button>
    </section>}
  </main>;
}
