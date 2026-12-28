import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { authClient } from '../../api/authClient';
import { calculatePaper, createPaper, exportPaper, reopenPaper, savePaper } from '../../api/paperClient';
import type { PaperCalculation, PaperConfiguration, PaperFamily, SavedPaper } from '../../api/paperClient';
import { useProjectWriteAccess } from '../../projects/useProjectWriteAccess';
import PaperTemplateAssistance from '../../assistance/PaperTemplateAssistance';
import './paper-calculation.css';

const fields: Record<PaperFamily, string[]> = {
  CUBE: ['edge'], CUBOID: ['width', 'depth', 'height'],
  TRIANGULAR_PRISM: ['a', 'b', 'c', 'length'], SQUARE_PYRAMID: ['baseEdge', 'height'],
};
const labels: Record<PaperFamily, string> = {
  CUBE: 'Cube', CUBOID: 'Cuboid', TRIANGULAR_PRISM: 'Triangular prism', SQUARE_PYRAMID: 'Square pyramid',
};
const initial: PaperConfiguration = {
  studio: 'PAPER', modelFamily: 'CUBE', dimensions: { unit: 'mm', parameters: { edge: '50' } },
  sheet: { source: 'CUSTOM', unit: 'mm', width: '210', height: '297', orientation: 'PORTRAIT',
    margins: { unit: 'mm', top: '10', right: '10', bottom: '10', left: '10' } },
  stock: { source: 'CUSTOM', category: 'PAPER', gsm: '250', thickness: { value: '0.3', unit: 'mm' } }, copies: 1,
};
function deadline() {
  return new Date(Date.now() + 120_000).toISOString().replace(/\.(\d{3})Z$/, (_, ms: string) => `.${ms}000Z`);
}
function selectedProject() {
  const [path, query = ''] = window.location.hash.split('?', 2);
  if (path !== '#/paper-calculation') return '';
  const params = new URLSearchParams(query);
  const id = params.get('projectId') ?? '';
  return /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(id) ? id : '';
}
function download(blob: Blob, name: string) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url; link.download = name;
  document.body.appendChild(link); link.click(); link.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function NetPreview({ result }: { result: PaperCalculation }) {
  const design = result.assessment.design;
  const points = [...design.net.faces, ...design.net.tabs].flatMap(part => part.points);
  if (!points.length) return null;
  const minX = Math.min(...points.map(p => p.x)), maxX = Math.max(...points.map(p => p.x));
  const minY = Math.min(...points.map(p => p.y)), maxY = Math.max(...points.map(p => p.y));
  const pad = Math.max(maxX - minX, maxY - minY) * .04;
  return <svg className="paper-net-preview" role="img" aria-label="Generated Paper net with cut and fold lines"
    viewBox={`${minX - pad} ${-maxY - pad} ${maxX - minX + 2 * pad} ${maxY - minY + 2 * pad}`}>
    <g transform="scale(1,-1)">
      {design.net.faces.map(face => <polygon key={face.id} fill="#e5f1ec"
        points={face.points.map(p => `${p.x},${p.y}`).join(' ')} />)}
      {design.net.tabs.map((tab, index) => <polygon key={index} fill="#f5e9cb"
        points={tab.points.map(p => `${p.x},${p.y}`).join(' ')} />)}
      {design.markings.cutLines.map(line => <line key={line.id} x1={line.start.x} y1={line.start.y}
        x2={line.end.x} y2={line.end.y} stroke="#182b26" strokeWidth="1" vectorEffect="non-scaling-stroke" />)}
      {design.markings.foldLines.map(line => <line key={line.id} x1={line.start.x} y1={line.start.y}
        x2={line.end.x} y2={line.end.y} stroke="#176b5d" strokeWidth="1" strokeDasharray="4 3"
        vectorEffect="non-scaling-stroke" />)}
    </g>
  </svg>;
}

export function PaperCalculationPage() {
  const [input, setInput] = useState<PaperConfiguration>(initial);
  const [result, setResult] = useState<PaperCalculation | null>(null);
  const [saved, setSaved] = useState<SavedPaper | null>(null);
  const [savedKey, setSavedKey] = useState('');
  const [name, setName] = useState('Paper project');
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState('');
  const [ready, setReady] = useState(false);
  const request = useRef(0);
  const pending = useRef<{ key: string; id: string; deadline: string } | null>(null);
  const shell = useRef<{ id: string; version: number; name: string } | null>(null);
  const create = useRef<{ id: string; deadline: string } | null>(null);
  const canWrite = useProjectWriteAccess(saved?.projectId ?? (selectedProject() || null));

  useEffect(() => {
    let active = true;
    authClient.session().then(async session => {
      if (!active) return;
      setReady(Boolean(session));
      const id = selectedProject();
      if (session && id) {
        try {
          const project = await reopenPaper(id);
          if (!active) return;
          setSaved(project); setSavedKey(JSON.stringify(project.configuration)); setName(project.name);
          if (project.configuration.modelFamily) setInput(project.configuration);
          shell.current = { id, version: project.version, name: project.name };
        } catch { if (active) setMessage('This Paper project could not be opened.'); }
      }
    }).catch(() => { if (active) setMessage('Session could not be verified.'); });
    return () => { active = false; };
  }, []);

  function change(next: PaperConfiguration) {
    request.current++; setInput(next); setResult(null); setMessage(''); setBusy(false);
  }
  function family(value: PaperFamily) {
    change({ ...input, modelFamily: value,
      dimensions: { unit: 'mm', parameters: Object.fromEntries(fields[value].map(field => [field, '50'])) } });
  }
  function dimension(field: string, value: string) {
    change({ ...input, dimensions: { unit: 'mm', parameters: { ...input.dimensions.parameters, [field]: value } } });
  }
  async function calculate(event: FormEvent) {
    event.preventDefault();
    const id = ++request.current; setBusy(true); setMessage('');
    try { const response = await calculatePaper(input); if (id === request.current) setResult(response); }
    catch { if (id === request.current) setMessage('Calculation failed. Check geometry, dimensions and sheet settings.'); }
    finally { if (id === request.current) setBusy(false); }
  }
  async function save() {
    if (!ready || !result || busy || !canWrite) return;
    setBusy(true); setMessage('');
    try {
      let project = shell.current;
      if (!project) {
        if (!create.current) create.current = { id: crypto.randomUUID(), deadline: deadline() };
        const created = await createPaper(name, create.current.id, create.current.deadline);
        if (!('project' in created)) {
          const recovered = await reopenPaper(created.projectId);
          project = { id: recovered.projectId, version: recovered.version, name: recovered.name };
        } else project = { id: created.project.projectId, version: created.project.currentVersion, name: created.project.name };
        shell.current = project;
      }
      const key = JSON.stringify({ project, input });
      if (pending.current && pending.current.key !== key) {
        setMessage('Resolve the previous save before changing this project.'); return;
      }
      if (!pending.current) pending.current = { key, id: crypto.randomUUID(), deadline: deadline() };
      const response = await savePaper(project.id, project.version, input, pending.current.id, pending.current.deadline);
      const next: SavedPaper = { projectId: project.id, revisionId: response.revision.revisionId,
        version: response.revision.version, name: project.name, configuration: input };
      shell.current = { ...project, version: next.version }; pending.current = null;
      setSaved(next); setSavedKey(JSON.stringify(input)); setMessage('Paper revision saved.');
    } catch { setMessage('Save outcome could not be confirmed. Retry the same save to reconcile it.'); }
    finally { setBusy(false); }
  }
  async function exportFile(format: 'PDF' | 'SVG') {
    if (!saved || savedKey !== JSON.stringify(input)) return;
    setBusy(true); setMessage('');
    try { download(await exportPaper(saved, format), `makerverse-paper-${saved.projectId}-r${saved.version}.${format === 'PDF' ? 'pdf' : 'zip'}`); }
    catch { setMessage('Export failed. Verify the saved revision and sheet fit.'); }
    finally { setBusy(false); }
  }
  return <main className="paper-calculation">
    <h1>Paper Studio</h1>
    <p>Generate printable nets with fixed 8 mm tabs. Dimensions are in millimetres.</p>
    <PaperTemplateAssistance input={input} disabled={busy} onApply={change} />
    <form onSubmit={calculate}>
      <fieldset disabled={busy}>
        <legend>Model</legend>
        <label>Shape <select value={input.modelFamily} onChange={e => family(e.target.value as PaperFamily)}>
          {Object.entries(labels).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
        </select></label>
        {fields[input.modelFamily].map(field => <label key={field}>{field} (mm)
          <input required inputMode="decimal" value={input.dimensions.parameters[field] ?? ''}
            onChange={e => dimension(field, e.target.value)} /></label>)}
      </fieldset>
      <fieldset disabled={busy}>
        <legend>Sheet and stock</legend>
        {(['width', 'height'] as const).map(field => <label key={field}>Sheet {field} (mm)
          <input required inputMode="decimal" value={input.sheet[field]}
            onChange={e => change({ ...input, sheet: { ...input.sheet, [field]: e.target.value } })} /></label>)}
        <label>Orientation <select value={input.sheet.orientation} onChange={e => change({ ...input,
          sheet: { ...input.sheet, orientation: e.target.value as 'PORTRAIT' | 'LANDSCAPE' } })}>
          <option value="PORTRAIT">Portrait</option><option value="LANDSCAPE">Landscape</option></select></label>
        {(['top', 'right', 'bottom', 'left'] as const).map(field => <label key={field}>{field} margin (mm)
          <input required inputMode="decimal" value={input.sheet.margins[field]} onChange={e => change({ ...input,
            sheet: { ...input.sheet, margins: { ...input.sheet.margins, [field]: e.target.value } } })} /></label>)}
        <label>Stock <select value={input.stock.category} onChange={e => change({ ...input,
          stock: { ...input.stock, category: e.target.value as 'PAPER' | 'CARD' } })}>
          <option value="PAPER">Paper</option><option value="CARD">Card</option></select></label>
        <label>Weight (g/m²)<input required inputMode="decimal" value={input.stock.gsm}
          onChange={e => change({ ...input, stock: { ...input.stock, gsm: e.target.value } })} /></label>
        <label>Thickness (mm)<input required inputMode="decimal" value={input.stock.thickness.value}
          onChange={e => change({ ...input, stock: { ...input.stock, thickness: { unit: 'mm', value: e.target.value } } })} /></label>
        <label>Copies<input required type="number" min="1" max="100" value={input.copies}
          onChange={e => change({ ...input, copies: Number(e.target.value) })} /></label>
      </fieldset>
      <button disabled={busy || !ready} type="submit">Calculate Paper net</button>
    </form>
    {message && <p role="status">{message}</p>}
    {result && <section aria-label="Paper calculation results">
      <h2>Net and sheet assessment</h2>
      <NetPreview result={result} />
      <p>Sheet fit: {result.assessment.layout.status}</p>
      <p>{result.assessment.design.net.faces.length} panels, {result.assessment.design.net.tabs.length} tabs</p>
      {result.assessment.layout.findings.map(f => <p key={f.code}>{f.message}</p>)}
      {result.estimate && <><p>{result.estimate.sheets} sheets for {result.estimate.copies} copies</p>
        {result.estimate.warnings.map(w => <p key={w}>{w}</p>)}</>}
      <h3>Assembly instructions</h3>
      <ol>{result.assessment.design.instructions.map(i => <li key={i.index}>{i.text}</li>)}</ol>
      <label>Project name<input value={name} maxLength={120} disabled={Boolean(shell.current) || busy}
        onChange={e => setName(e.target.value)} /></label>
      <button type="button" disabled={busy || !ready || !canWrite} onClick={save}>Save Paper revision</button>
      <button type="button" disabled={busy || !saved || savedKey !== JSON.stringify(input) || !result.estimate}
        onClick={() => exportFile('PDF')}>Export PDF</button>
      <button type="button" disabled={busy || !saved || savedKey !== JSON.stringify(input) || !result.estimate}
        onClick={() => exportFile('SVG')}>Export SVG ZIP</button>
    </section>}
  </main>;
}
