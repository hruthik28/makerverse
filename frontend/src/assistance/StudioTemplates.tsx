import { useRef, useState } from 'react';
import { AuthApiError, authClient } from '../api/authClient';

type Studio = 'PAPER' | 'BOOK' | 'BRICK';
type Template = { id: string; version: number; studio: Studio; label: string; requiredInputs: string[] };
type Suggestion = { outcome: 'UNSUPPORTED' | 'CONFIRM_REQUIRED' | 'CLARIFICATION_REQUIRED'; candidates: Template[] };
type Receipt = { operationId: string; projectId: string; revisionId: string; revisionVersion: number;
  templateId: string; templateVersion: number; outcome: string };
type Saved = { configuration: Record<string, unknown>; currentVersion: number; version?: number; revisionVersion?: number };
type Operation = { operationId: string; projectId: string; expectedVersion: number; templateVersion: number;
  confirmed: true; configuration: Record<string, unknown>; deadline: string; template: Template };

function prepareConfiguration(template: Template, original: Record<string, unknown>) {
  const config = structuredClone(original);
  const paper: Record<string, { family: string; parameters: Record<string, string> }> = {
    'paper-cube': { family: 'CUBE', parameters: { edge: '20' } },
    'paper-cuboid': { family: 'CUBOID', parameters: { width: '30', depth: '20', height: '25' } },
    'paper-triangular-prism': { family: 'TRIANGULAR_PRISM', parameters: { a: '20', b: '20', c: '20', length: '30' } },
    'paper-square-pyramid': { family: 'SQUARE_PYRAMID', parameters: { baseEdge: '25', height: '30' } },
  };
  if (template.studio === 'PAPER') {
    const choice = paper[template.id];
    config.modelFamily = choice.family; config.dimensions = { unit: 'mm', parameters: choice.parameters };
  } else if (template.studio === 'BOOK') {
    config.bindingType = template.id === 'book-saddle-stitch' ? 'SADDLE_STITCH' : 'PAMPHLET_STITCH';
  } else config.catalogueVersion = 1;
  return config;
}

export default function StudioTemplates() {
  const [studio, setStudio] = useState<Studio>('PAPER');
  const [query, setQuery] = useState('');
  const [result, setResult] = useState<Suggestion | null>(null);
  const [selection, setSelection] = useState<Template | null>(null);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  const [projectId, setProjectId] = useState('');
  const [version, setVersion] = useState('');
  const [configuration, setConfiguration] = useState('');
  const [confirmed, setConfirmed] = useState(false);
  const [receipt, setReceipt] = useState<Receipt | null>(null);
  const [uncertain, setUncertain] = useState(false);
  const pending = useRef<Operation | null>(null);

  async function loadProject() {
    if (!selection || !/^[0-9a-f-]{36}$/.test(projectId) || !/^[1-9][0-9]*$/.test(version)) {
      setMessage('Enter a project ID and current revision number.'); return;
    }
    setBusy(true); setMessage(''); setConfiguration(''); setConfirmed(false); setReceipt(null);
    try {
      const base = selection.studio === 'PAPER' ? '/api/v1/paper/projects/'
        : selection.studio === 'BOOK' ? '/api/v1/book/saved-configurations/' : '/api/v1/brick/saved-configurations/';
      const saved = await authClient.getAuthenticatedJson<Saved>(`${base}${projectId}/revisions/${version}`);
      if ((saved.version ?? saved.revisionVersion) !== saved.currentVersion) {
        setMessage('Load the current revision before applying a template.'); return;
      }
      const original = { ...saved.configuration };
      if (selection.studio === 'BRICK') {
        delete original.catalogueRelease;
      }
      setConfiguration(JSON.stringify(prepareConfiguration(selection, original), null, 2));
      setMessage('Review the proposed configuration before confirming.');
    } catch { setMessage('The project could not be loaded. Check ownership and revision.'); }
    finally { setBusy(false); }
  }

  async function apply() {
    if (!selection || (!confirmed && !pending.current)) return;
    if (!pending.current) {
      try {
        const parsed: unknown = JSON.parse(configuration);
        if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) throw new Error();
        const deadline = new Date(Date.now() + 120_000).toISOString()
          .replace(/\.(\d{3})Z$/, (_, ms: string) => '.' + ms + '000Z');
        pending.current = { operationId: crypto.randomUUID(), projectId, expectedVersion: Number(version),
          templateVersion: selection.version, confirmed: true, configuration: parsed as Record<string, unknown>,
          deadline, template: selection };
      } catch { setMessage('Enter a valid JSON configuration.'); return; }
    }
    const op = pending.current;
    setBusy(true); setMessage('');
    try {
      const result = await authClient.postAuthenticatedJson<Receipt>(
        `/api/v1/studio-templates/${op.template.studio}/${op.template.id}/applications`,
        { operationId: op.operationId, projectId: op.projectId, expectedVersion: op.expectedVersion,
          templateVersion: op.templateVersion, confirmed: true, configuration: op.configuration }, op.deadline);
      setReceipt(result); pending.current = null; setUncertain(false);
      setMessage(`Template applied as revision ${result.revisionVersion}. Receipt ${result.operationId}.`);
      setConfiguration(''); setConfirmed(false);
    } catch (error) {
      if (error instanceof AuthApiError && error.status >= 400 && error.status < 500 && error.status !== 429) {
        pending.current = null; setUncertain(false);
        setMessage(error.status === 409 ? 'Revision changed. Reload the current revision.' : error.message);
      } else {
        setUncertain(true); setMessage('Outcome uncertain. Retry the same application to recover its receipt.');
      }
    } finally { setBusy(false); }
  }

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
      <button type="button" disabled={busy || uncertain} onClick={() => { setMessage('Template selection confirmed. No project was changed.'); }}>
        Confirm template selection
      </button>
      {__MAKERVERSE_V1_STUDIOS_UI_ENABLED__ && <fieldset disabled={busy || uncertain}><legend>Apply to an owned project</legend>
        <label>Project ID <input value={projectId} onChange={e => { setProjectId(e.target.value); setConfiguration(''); }} /></label>
        <label>Current revision <input value={version} onChange={e => { setVersion(e.target.value); setConfiguration(''); }} /></label>
        <button type="button" onClick={() => void loadProject()}>Load project configuration</button>
        {configuration && <>
          <label>Proposed configuration <textarea rows={12} value={configuration}
            onChange={e => { setConfiguration(e.target.value); setConfirmed(false); }} /></label>
          <label><input type="checkbox" checked={confirmed} onChange={e => setConfirmed(e.target.checked)} />
            Confirm this change creates a new revision</label>
        </>}
      </fieldset>}
      {__MAKERVERSE_V1_STUDIOS_UI_ENABLED__ && (configuration || uncertain) && <button type="button" disabled={busy || (!confirmed && !uncertain)}
        onClick={() => void apply()}>{uncertain ? 'Retry application' : 'Apply confirmed template'}</button>}
      <button type="button" disabled={busy || uncertain} onClick={() => { setSelection(null); setConfiguration(''); setConfirmed(false); }}>Cancel</button>
    </section>}
    {receipt && <p>Saved project {receipt.projectId}, revision {receipt.revisionVersion}, outcome {receipt.outcome}.</p>}
  </main>;
}
