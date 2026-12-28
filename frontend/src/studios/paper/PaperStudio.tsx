import { useEffect, useRef, useState } from 'react';
import { AuthApiError, authClient } from '../../api/authClient';
import RestoreRevisionButton from '../../projects/RestoreRevisionButton';

type Family = 'CUBE' | 'CUBOID' | 'TRIANGULAR_PRISM' | 'SQUARE_PYRAMID';
type Config = {
  studio: 'PAPER';
  modelFamily: Family;
  dimensions: { unit: 'mm'; parameters: Record<string, string> };
  sheet: { source: 'CUSTOM'; unit: 'mm'; width: string; height: string; orientation: 'PORTRAIT' | 'LANDSCAPE';
    margins: { unit: 'mm'; top: string; right: string; bottom: string; left: string } };
  copies: number;
};
type Point = { x: number; y: number };
type Preview = { net: { faces: Array<{ id: string; points: Point[] }>; tabs: Array<{ points: Point[] }>;
  folds: Array<{ faceA: string; edgeA: string }>; cutBounds: { minX: number; minY: number; maxX: number; maxY: number } };
  layout: { status: string; findings: Array<{ code: string; message: string }> };
  instructions: Array<{ text?: string; action?: string }> };
type Revision = { projectId: string; revisionId: string; version: number; currentVersion: number; configuration: Config };
type Pending = { createId: string; saveId: string; deadline: string; name: string; config: Config;
  projectId: string | null; expectedVersion: number };

const families: Record<Family, Record<string, string>> = {
  CUBE: { edge: '20' }, CUBOID: { width: '30', depth: '20', height: '25' },
  TRIANGULAR_PRISM: { a: '20', b: '20', c: '20', length: '30' },
  SQUARE_PYRAMID: { baseEdge: '25', height: '30' },
};
const initial: Config = { studio: 'PAPER', modelFamily: 'CUBE',
  dimensions: { unit: 'mm', parameters: { ...families.CUBE } },
  sheet: { source: 'CUSTOM', unit: 'mm', width: '297', height: '420', orientation: 'PORTRAIT',
    margins: { unit: 'mm', top: '10', right: '10', bottom: '10', left: '10' } }, copies: 1 };
const deadline = () => new Date(Date.now() + 120_000).toISOString().replace(/\.(\d{3})Z$/, (_, ms: string) => '.' + ms + '000Z');
const points = (vertices: Point[]) => vertices.map(p => `${p.x},${p.y}`).join(' ');

function NetView({ preview }: { preview: Preview }) {
  const { net } = preview;
  const b = net.cutBounds;
  const pad = 3;
  const edge = (face: { points: Point[] }, name: string) => {
    const index = (face.points.length === 4 ? ['S', 'E', 'N', 'W'] : ['A', 'B', 'C']).indexOf(name);
    return index < 0 ? null : [face.points[index], face.points[(index + 1) % face.points.length]];
  };
  return <svg role="img" aria-label="Calculated Paper net" style={{ width: '100%', maxWidth: 620, maxHeight: 420 }}
    viewBox={`${b.minX - pad} ${b.minY - pad} ${b.maxX - b.minX + 2 * pad} ${b.maxY - b.minY + 2 * pad}`}>
    {net.faces.map(face => <polygon key={face.id} points={points(face.points)} fill="#e7f0fa" stroke="#264763" strokeWidth=".5" />)}
    {net.tabs.map((tab, i) => <polygon key={i} points={points(tab.points)} fill="#f8e6b4" stroke="#795719" strokeWidth=".5" />)}
    {net.folds.map((fold, i) => {
      const face = net.faces.find(f => f.id === fold.faceA);
      const segment = face && edge(face, fold.edgeA);
      return segment && <line key={i} x1={segment[0].x} y1={segment[0].y} x2={segment[1].x} y2={segment[1].y}
        stroke="#1766b0" strokeWidth=".8" strokeDasharray="2 1" />;
    })}
    {net.faces.map(face => <text key={face.id} x={face.points.reduce((n, p) => n + p.x, 0) / face.points.length}
      y={face.points.reduce((n, p) => n + p.y, 0) / face.points.length} textAnchor="middle" fontSize="3">{face.id}</text>)}
  </svg>;
}

export default function PaperStudio() {
  const [session, setSession] = useState<'checking' | 'signed-out' | 'ready' | 'error'>('checking');
  const [config, setConfig] = useState<Config>(initial);
  const [preview, setPreview] = useState<Preview | null>(null);
  const [previewKey, setPreviewKey] = useState('');
  const [name, setName] = useState('Paper project');
  const [project, setProject] = useState<Revision | null>(null);
  const [lookupId, setLookupId] = useState('');
  const [lookupVersion, setLookupVersion] = useState('1');
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  const [uncertain, setUncertain] = useState(false);
  const pending = useRef<Pending | null>(null);
  const configKey = JSON.stringify(config);

  useEffect(() => {
    let active = true;
    authClient.session().then(user => { if (active) setSession(user ? 'ready' : 'signed-out'); })
      .catch(() => { if (active) setSession('error'); });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (session !== 'ready') return;
    let active = true;
    const timer = window.setTimeout(() => {
      authClient.postAuthenticatedJson<Preview>('/api/v1/paper/preview', config)
        .then(result => { if (active) { setPreview(result); setPreviewKey(configKey); } })
        .catch(() => { if (active) { setPreview(null); setPreviewKey(''); } });
    }, 350);
    return () => { active = false; window.clearTimeout(timer); };
  }, [config, configKey, session]);

  function changeFamily(family: Family) {
    setConfig(c => ({ ...c, modelFamily: family, dimensions: { unit: 'mm', parameters: { ...families[family] } } }));
  }
  async function save() {
    if (busy) return;
    if (!pending.current) pending.current = { createId: crypto.randomUUID(), saveId: crypto.randomUUID(),
      deadline: deadline(), name, config: structuredClone(config), projectId: project?.projectId ?? null,
      expectedVersion: project?.currentVersion ?? 1 };
    const operation = pending.current;
    setBusy(true); setMessage('');
    try {
      if (!operation.projectId) {
        const created = await authClient.postAuthenticatedJson<{ project?: { projectId: string }; projectId?: string }>(
          '/api/v1/projects', { operationId: operation.createId, name: operation.name, studio: 'PAPER' }, operation.deadline);
        operation.projectId = created.project?.projectId ?? created.projectId ?? null;
        if (!operation.projectId) throw new Error('Missing project identity');
      }
      await authClient.putAuthenticatedJson(`/api/v1/projects/${operation.projectId}/configuration`, {
        requestId: operation.saveId, expectedVersion: operation.expectedVersion, studioSchemaVersion: 1,
        derivationVersion: 'PAPER-GEOMETRY-NET-1', configuration: operation.config,
      }, operation.deadline);
      const saved = await authClient.getAuthenticatedJson<Revision>(
        `/api/v1/paper/projects/${operation.projectId}/revisions/${operation.expectedVersion + 1}`);
      setProject(saved); setConfig(saved.configuration); setLookupId(saved.projectId); setLookupVersion(String(saved.version));
      pending.current = null; setUncertain(false); setMessage('Revision saved.');
    } catch (error) {
      if (error instanceof AuthApiError && error.status >= 400 && error.status < 500 && error.status !== 429) {
        pending.current = null; setUncertain(false);
        setMessage(error.status === 409 ? 'Save conflict or expired operation. Reopen the current revision before saving.' : error.message);
      } else {
        setUncertain(true); setMessage('Save outcome is uncertain. Retry the same operation to recover its result.');
      }
    } finally { setBusy(false); }
  }
  async function reopen() {
    if (busy || pending.current) return;
    if (!/^[0-9a-f-]{36}$/.test(lookupId) || !/^[1-9][0-9]*$/.test(lookupVersion)) {
      setMessage('Enter a project ID and positive revision number.'); return;
    }
    setBusy(true);
    try {
      const saved = await authClient.getAuthenticatedJson<Revision>(
        `/api/v1/paper/projects/${lookupId}/revisions/${lookupVersion}`);
      if (!saved.configuration?.sheet || !saved.configuration?.dimensions) throw new Error('Incomplete revision');
      setProject(saved); setConfig(saved.configuration); setMessage('Revision reopened. Saving creates a new revision.');
    } catch { setMessage('This revision could not be opened. Check the project and revision.'); }
    finally { setBusy(false); }
  }
  async function download(format: 'PDF' | 'SVG') {
    if (!project || configKey !== JSON.stringify(project.configuration) || project.version !== project.currentVersion) return;
    setBusy(true);
    try {
      const response = await fetch(`/api/v1/paper/projects/${project.projectId}/revisions/${project.version}/export?format=${format}`,
        { credentials: 'same-origin', cache: 'no-store' });
      if (!response.ok) throw new Error('Export blocked');
      const url = URL.createObjectURL(await response.blob());
      const link = document.createElement('a'); link.href = url;
      link.download = `makerverse-paper-${project.projectId}-r${project.version}.${format === 'PDF' ? 'pdf' : 'zip'}`;
      link.click(); window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      setMessage('Export downloaded.');
    } catch { setMessage('Export was blocked. Check the current saved revision and layout.'); }
    finally { setBusy(false); }
  }
  const valid = previewKey === configKey && preview?.layout.status === 'FITS';
  const exportable = valid && project && project.version === project.currentVersion && configKey === JSON.stringify(project.configuration);
  if (session !== 'ready') return <main id="main-content" className="content-sheet"><h1>Paper Studio</h1>
    <p>{session === 'checking' ? 'Checking session…' : session === 'error' ? 'Session unavailable.' : 'Sign in to use Paper Studio.'}</p>
    <a href="#/auth">Sign in</a></main>;
  return <main id="main-content" className="content-sheet">
    <h1>Paper Studio</h1><p>Generate a connected printable net in millimetres.</p>
    <fieldset disabled={busy || uncertain}><legend>Design</legend>
      <label>Project name <input value={name} onChange={e => setName(e.target.value)} /></label>
      <label>Shape <select value={config.modelFamily} onChange={e => changeFamily(e.target.value as Family)}>
        {Object.keys(families).map(f => <option key={f} value={f}>{f.replaceAll('_', ' ')}</option>)}</select></label>
      {Object.entries(config.dimensions.parameters).map(([key, value]) => <label key={key}>{key} (mm)
        <input value={value} onChange={e => setConfig(c => ({ ...c, dimensions: { ...c.dimensions,
          parameters: { ...c.dimensions.parameters, [key]: e.target.value } } }))} /></label>)}
      {(['width', 'height'] as const).map(key => <label key={key}>Sheet {key} (mm)
        <input value={config.sheet[key]} onChange={e => setConfig(c => ({ ...c, sheet: { ...c.sheet, [key]: e.target.value } }))} /></label>)}
      <label>Orientation <select value={config.sheet.orientation} onChange={e => setConfig(c => ({ ...c, sheet: {
        ...c.sheet, orientation: e.target.value as 'PORTRAIT' | 'LANDSCAPE' } }))}>
        <option>PORTRAIT</option><option>LANDSCAPE</option></select></label>
      {(['top', 'right', 'bottom', 'left'] as const).map(key => <label key={key}>{key} margin (mm)
        <input value={config.sheet.margins[key]} onChange={e => setConfig(c => ({ ...c, sheet: { ...c.sheet,
          margins: { ...c.sheet.margins, [key]: e.target.value } } }))} /></label>)}
      <label>Copies <input type="number" min={1} max={100} value={config.copies}
        onChange={e => setConfig(c => ({ ...c, copies: Number(e.target.value) }))} /></label>
    </fieldset>
    <section aria-label="Paper preview"><h2>Preview</h2>
      {preview && previewKey === configKey ? <><NetView preview={preview} />
        <p>{preview.layout.status === 'FITS' ? 'Layout fits.' : 'Layout does not fit.'}</p>
        {preview.layout.findings.map(f => <p key={f.code}>{f.message}</p>)}</>
        : <p>Enter valid dimensions and sheet settings to preview.</p>}
    </section>
    <button disabled={busy || (!valid && !uncertain)} onClick={save}>{uncertain ? 'Retry save' : 'Save revision'}</button>
    {project && <p>Project {project.projectId}, revision {project.version}</p>}
    {project && project.version !== project.currentVersion && <RestoreRevisionButton studio="PAPER"
      projectId={project.projectId} sourceVersion={project.version} currentVersion={project.currentVersion}
      onRestored={version => { setLookupVersion(String(version)); setProject(null); setMessage('Revision restored. Reopen the new revision.'); }} />}
    <fieldset disabled={busy || uncertain}><legend>Reopen revision</legend>
      <label>Project ID <input value={lookupId} onChange={e => setLookupId(e.target.value)} /></label>
      <label>Revision <input value={lookupVersion} onChange={e => setLookupVersion(e.target.value)} /></label>
      <button onClick={reopen}>Reopen revision</button>
    </fieldset>
    <button disabled={busy || !exportable} onClick={() => download('PDF')}>Download PDF</button>
    <button disabled={busy || !exportable} onClick={() => download('SVG')}>Download SVG ZIP</button>
    <p role="status">{message}</p>
  </main>;
}
