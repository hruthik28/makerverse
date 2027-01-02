import { useEffect, useRef, useState } from 'react';
import type { PointerEvent } from 'react';
import { useAppSession } from '../../auth/AppSession';
import { assessPaper, createPaper, derivePaper, openPaper, paperAvailable, paperCanvasHistory, openPaperCanvasRevision, savePaperCanvasV2, exportPaperCanvasRevision, paperMutationDeadline } from '../../api/paperClient';
import { AuthApiError } from '../../api/authClient';
import type { PaperAssessment, PaperCanvasRevision, PaperCanvasV2, PaperConfig, PaperDesign, PaperFamily, PaperProject } from '../../api/paperClient';
import { svgPoint, useEditHistory } from '../editHistory';import { useTouchDrag } from '../useTouchDrag';
import { usePinchZoom } from '../usePinchZoom';
import { FoldPreview } from './FoldPreview';
import { SolidView } from './SolidView';
import { PaperPreview } from './PaperPreview';
import { OrigamiWorkbench } from './OrigamiWorkbench';
import { StudioHeader } from '../StudioHeader';
import './paper-workspace.css';

const presets: Record<PaperFamily, Record<string, string>> = {
  CUBE: { edge: '25.0' }, CUBOID: { width: '30.0', depth: '20.0', height: '40.0' },
  TRIANGULAR_PRISM: { a: '25.0', b: '25.0', c: '25.0', length: '35.0' },
  SQUARE_PYRAMID: { baseEdge: '30.0', height: '35.0' },
};
type Draft = { config: PaperConfig; x: number; y: number; rotation: number };
// The persisted canvas includes placement and fold stage as well as dimensions.
const canvasKey = (draft: Draft, step: number) => JSON.stringify({ draft, step });
type PendingCanvasWrite = {
  project: PaperProject | null; name: string; createId: string; createDeadline: string;
  saveId: string; saveDeadline: string; configuration: PaperCanvasV2; key: string;
  restoreVersion?: number;
};
const initial = (): Draft => ({ config: { studio: 'PAPER', modelFamily: 'CUBE',
  dimensions: { unit: 'mm', parameters: { ...presets.CUBE } } }, x: 105, y: 148.5, rotation: 0 });
const snap = (n: number) => Math.round(n * 2) / 2;
const labels: Record<PaperFamily, string> = { CUBE: 'Cube', CUBOID: 'Cuboid',
  TRIANGULAR_PRISM: 'Triangular prism', SQUARE_PYRAMID: 'Square pyramid' };

export default function PaperWorkspace() {
  const { user: appUser, status: appStatus } = useAppSession();
  const history = useEditHistory(initial());
  const { value: draft, commit } = history;
  const [state, setState] = useState<'checking' | 'signed-out' | 'available' | 'unavailable'>('checking');
  const [design, setDesign] = useState<PaperDesign | null>(null);
  const [designKey, setDesignKey] = useState('');
  const [assessment, setAssessment] = useState<PaperAssessment | null>(null);
  const [savedKey, setSavedKey] = useState('');
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [project, setProject] = useState<PaperProject | null>(null);
  const [selectedRevision, setSelectedRevision] = useState<PaperCanvasRevision | null>(null);
  const [historyVersions, setHistoryVersions] = useState<number[]>([]);
  const [canvasObjectId] = useState(() => crypto.randomUUID());
  const [name, setName] = useState('Paper design');
  const [openId, setOpenId] = useState('');
  const [busy, setBusy] = useState(false);
  const [saveUnknown, setSaveUnknown] = useState(false);
  const pendingWrite = useRef<PendingCanvasWrite | null>(null);
  const [step, setStep] = useState(0);
  const [view, setView] = useState<'net' | 'solid' | 'fold' | 'origami'>('net');
  const [zoom, setZoom] = useState(1);
  const [pan, setPan] = useState({ x: 0, y: 0 });
  const [angle, setAngle] = useState(35);
  const [tilt, setTilt] = useState(25);
  const [selected, setSelected] = useState(true);
  const svg = useRef<SVGSVGElement>(null);
  const touch = useTouchDrag((id, target, x, y) => {
    if (svg.current && svg.current.contains(target) && Object.hasOwn(presets, id)) {
      const p = svgPoint(svg.current, x, y); family(id as PaperFamily, snap(p.x), snap(p.y));
    }
  });
  const drag = useRef<{ mode: 'move' | 'resize' | 'pan'; before: Draft; x: number; y: number;
    clientX: number; clientY: number; pan: { x: number; y: number }; field: string; dimension: number } | null>(null);
  const pinch = usePinchZoom(zoom, setZoom, () => {
    if (drag.current && drag.current.mode !== 'pan') history.preview(drag.current.before);
    drag.current=null;
  });
  const configKey = JSON.stringify(draft.config);
  const validDesign = designKey === configKey ? design : null;
  const displayDesign = validDesign ?? (drag.current?.mode === 'resize' ? design : null);
  useEffect(() => {
    let active = true;
    if (appStatus === 'checking') return;
    if (appStatus === 'unavailable') { setState('unavailable'); return; }
    if (!appUser) { setState('signed-out'); return; }
    void (async () => {
      try { const availability = await paperAvailable(); if (active) setState(availability.available ? 'available' : 'unavailable'); }
      catch { if (active) setState('unavailable'); }
    })();
    return () => { active = false; };
  }, [appUser, appStatus]);
  useEffect(() => {
    if (state !== 'available') return;
    let active = true;
    const timer = window.setTimeout(() => {
      derivePaper(JSON.parse(configKey) as PaperConfig).then(result => {
        if (active) { setDesign(result); setDesignKey(configKey); setError(''); }
      }).catch(() => { if (active) { setDesign(null); setError('These dimensions cannot form a valid net. Check the dimensions and triangle constraints.'); } });
    }, 150);
    return () => { active = false; window.clearTimeout(timer); };
  }, [configKey, state]);
  useEffect(() => {
    setAssessment(null);
    if (!validDesign || state !== 'available') return;
    let active = true;
    const timer = window.setTimeout(() => {
      assessPaper(JSON.parse(configKey) as PaperConfig).then(value => { if (active) setAssessment(value); })
        .catch(() => { if (active) setError('Sheet assessment is unavailable. Try again shortly.'); });
    }, 300);
    return () => { active = false; window.clearTimeout(timer); };
  }, [configKey, validDesign, state]);
  function family(value: PaperFamily, x = 105, y = 148.5) {
    commit({ config: { studio: 'PAPER', modelFamily: value, dimensions: { unit: 'mm', parameters: { ...presets[value] } } },
      x, y, rotation: 0 }); setSelected(true); setStep(0); setView('net');
  }
  function dimension(field: string, value: string) {
    commit({ ...draft, config: { ...draft.config, dimensions: { unit: 'mm',
      parameters: { ...draft.config.dimensions.parameters, [field]: value } } } });
  }
  const bounds = displayDesign?.net.cutBounds;
  const width = bounds ? bounds.maxX - bounds.minX : 0;
  const height = bounds ? bounds.maxY - bounds.minY : 0;
  const rotated = draft.rotation % 180 !== 0;
  const halfW = (rotated ? height : width) / 2, halfH = (rotated ? width : height) / 2;
  const fits = !!bounds && draft.x - halfW >= 5 && draft.x + halfW <= 205 && draft.y - halfH >= 5 && draft.y + halfH <= 292;
  function begin(event: PointerEvent<SVGElement>, mode: 'move' | 'resize' | 'pan', dimensionField?: string) {
    if (!svg.current || event.button !== 0) return;
    event.stopPropagation(); svg.current.setPointerCapture(event.pointerId);
    const point = svgPoint(svg.current, event.clientX, event.clientY);
    const field = dimensionField ?? Object.keys(presets[draft.config.modelFamily])[0];
    drag.current = { mode, before: draft, x: point.x, y: point.y, clientX: event.clientX, clientY: event.clientY,
      pan, field, dimension: Number(draft.config.dimensions.parameters[field]) };
    if (mode === 'move') setSelected(true);
  }
  function move(event: PointerEvent<SVGElement>) {
    if (!drag.current || !svg.current) return;
    const d = drag.current, point = svgPoint(svg.current, event.clientX, event.clientY);
    if (d.mode === 'pan') {
      const scale = svg.current.getScreenCTM()?.a || 1;
      setPan({ x: d.pan.x - (event.clientX - d.clientX) / scale, y: d.pan.y - (event.clientY - d.clientY) / scale });
    } else if (d.mode === 'move') {
      const near = (n: number, guide: number) => Math.abs(n-guide)<2 ? guide : snap(n);
      const x = near(d.before.x + point.x - d.x, 105), y = near(d.before.y + point.y - d.y, 148.5);
      history.preview({ ...d.before, x, y });
    } else {
      const value = Math.max(1, Math.min(10000, Math.round((d.dimension + (point.x - d.x) / 3) * 10) / 10));
      history.preview({ ...d.before, config: { ...d.before.config, dimensions: { unit: 'mm',
        parameters: { ...d.before.config.dimensions.parameters, [d.field]: value.toFixed(1) } } } });
    }
  }
  function end() {
    if (!drag.current) return;
    const d = drag.current; drag.current = null;
    if (d.mode !== 'pan') {
      if (d.mode === 'move' && !fits) history.preview(d.before);
      else history.finish(d.before);
    }
  }
  function keyboard(event: React.KeyboardEvent<SVGSVGElement>) {
    if (event.target !== event.currentTarget) return;
    const delta: Record<string, [number, number]> = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] };
    if (delta[event.key] && selected) {
      event.preventDefault(); const [dx, dy] = delta[event.key];
      const next = { ...draft, x: draft.x + dx, y: draft.y + dy };
      if (next.x >= 5 + halfW && next.x <= 205 - halfW && next.y >= 5 + halfH && next.y <= 292 - halfH) commit(next);
    }
  }
  function prepareWrite(configuration: PaperCanvasV2, key: string, restoreVersion?: number): PendingCanvasWrite {
    return { project, name: name.trim(), createId: crypto.randomUUID(), createDeadline: paperMutationDeadline(),
      saveId: crypto.randomUUID(), saveDeadline: paperMutationDeadline(), configuration, key, restoreVersion };
  }

  async function writeCanvas(operation: PendingCanvasWrite, retry = false) {
    pendingWrite.current = operation;
    setBusy(true); setError(''); setNotice('');
    try {
      if (!operation.project) {
        operation.project = { ...await createPaper(operation.name, operation.createId, operation.createDeadline), configuration: {} };
        setProject(operation.project);
      }
      const p = operation.project;
      const saved = await savePaperCanvasV2(p.projectId, p.version, operation.configuration,
        operation.saveId, operation.saveDeadline);
      setProject({ ...p, version: saved.version });
      setSelectedRevision(null); setSavedKey(operation.key);
      setSaveUnknown(false); pendingWrite.current = null;
      if (operation.restoreVersion !== undefined) {
        const object = saved.configuration.objects[0];
        const config: PaperConfig = { studio: 'PAPER', modelFamily: object.modelFamily, dimensions: object.dimensions };
        commit({ config, x: object.centerXUm / 1000, y: object.centerYUm / 1000, rotation: object.quarterTurns * 90 });
        setStep(object.foldStage);
        setNotice('Restored revision ' + operation.restoreVersion + ' as revision ' + saved.version + '.');
      } else {
        setNotice('Saved revision ' + saved.version + '. Project ID: ' + saved.projectId);
      }
      // A failed history read cannot turn a confirmed write into an unknown save.
      try { setHistoryVersions((await paperCanvasHistory(saved.projectId)).map(item => item.version)); }
      catch { setError('The save succeeded, but revision history could not be refreshed.'); }
    } catch (reason) {
      const closed = reason instanceof AuthApiError &&
        (reason.code === 'MUTATION_INTENT_CLOSED' || reason.code === 'MUTATION_WINDOW_CLOSED');
      const rejected = !retry && reason instanceof AuthApiError && reason.status >= 400 && reason.status < 500
        && reason.status !== 408 && reason.status !== 429;
      if (closed || rejected) {
        pendingWrite.current = null; setSaveUnknown(false);
        setError(closed ? 'The save window closed without committing. Start a new save.'
          : 'The save was rejected. Reopen the latest revision before trying again.');
      } else {
        setSaveUnknown(true);
        setError('Save outcome unknown. Check the same save before starting another.');
      }
    } finally { setBusy(false); }
  }

  async function save() {
    if (!validDesign || busy || saveUnknown) return;
    const configuration: PaperCanvasV2 = { studio: 'PAPER',
        sheet: { widthUm: 210000, heightUm: 297000, topUm: 5000, rightUm: 5000, bottomUm: 5000, leftUm: 5000 },
        objects: [{ id: canvasObjectId, modelFamily: draft.config.modelFamily, dimensions: draft.config.dimensions,
          centerXUm: Math.round(draft.x * 1000), centerYUm: Math.round(draft.y * 1000), quarterTurns: draft.rotation / 90,
          foldStage: step, foldDirection: 'MOUNTAIN' }] };
    await writeCanvas(prepareWrite(configuration, canvasKey(draft, step)));
  }
  async function open() {
    setBusy(true); setError(''); setNotice('');
    try {
      const p = await openPaper(openId.trim());
      const canvas = p.configuration as unknown as Partial<PaperCanvasV2>;
      const object = Array.isArray(canvas.objects) ? canvas.objects[0] : undefined;
      const restoredConfig: PaperConfig = object
        ? { studio: 'PAPER', modelFamily: object.modelFamily, dimensions: object.dimensions }
        : p.configuration as PaperConfig;
      if (!restoredConfig.modelFamily || !restoredConfig.dimensions) throw new Error();
      let placement = { x: 105, y: 148.5, rotation: 0 };
      if (object) placement = { x: object.centerXUm / 1000, y: object.centerYUm / 1000, rotation: object.quarterTurns * 90 };
      const restoredDraft = { config: restoredConfig, ...placement };
      commit(restoredDraft); setProject({ ...p, configuration: restoredConfig }); setName(p.name);
      setSelectedRevision(null);
      setSavedKey(canvasKey(restoredDraft, object?.foldStage ?? 0)); setStep(object?.foldStage ?? 0); setHistoryVersions((await paperCanvasHistory(p.projectId)).map(item => item.version));
      setView('net'); setNotice('Opened revision ' + p.version + '.');
    } catch { setError('Project could not be opened. Check the project ID and account.'); }
    finally { setBusy(false); }
  }
  async function openHistory(version: number) {
    if (!project) return;
    setBusy(true); setError('');
    try {
      const revision = await openPaperCanvasRevision(project.projectId, version), object = revision.configuration.objects[0];
      if (!object) throw new Error();
      const config: PaperConfig = { studio: 'PAPER', modelFamily: object.modelFamily, dimensions: object.dimensions };
      const restoredDraft = { config, x: object.centerXUm / 1000, y: object.centerYUm / 1000, rotation: object.quarterTurns * 90 };
      commit(restoredDraft);
      setStep(object.foldStage); setSelectedRevision(revision); setSavedKey(canvasKey(restoredDraft, object.foldStage));
      setNotice('Opened historical revision ' + version + '.');
    } catch { setError('Historical revision could not be opened.'); }
    finally { setBusy(false); }
  }
  async function restoreRevision() {
    if (!project || !selectedRevision || busy || saveUnknown || selectedRevision.version >= project.version) return;
    const object = selectedRevision.configuration.objects[0];
    if (!object) return;
    const config: PaperConfig = { studio: 'PAPER', modelFamily: object.modelFamily, dimensions: object.dimensions };
    const restoredDraft = { config, x: object.centerXUm / 1000, y: object.centerYUm / 1000, rotation: object.quarterTurns * 90 };
    await writeCanvas(prepareWrite(selectedRevision.configuration, canvasKey(restoredDraft, object.foldStage), selectedRevision.version));
  }
  async function download(format: 'pdf'|'svg') {
    if (!project || savedKey !== canvasKey(draft, step) || assessment?.layout.status !== 'FITS') return;
    setBusy(true); setError('');
    try {
      const version = selectedRevision?.version ?? project.version;
      const blob = await exportPaperCanvasRevision(project.projectId, version, format);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url; link.download = `paper-${project.projectId}-r${version}.${format === 'svg' ? 'zip' : 'pdf'}`;
      link.click(); window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      setNotice('Export downloaded.');
    } catch { setError('Export failed. Reopen the current project and check sheet fit.'); }
    finally { setBusy(false); }
  }
  const span = 327 / zoom;
  return <div className="paper-workspace maker-studio maker-studio--paper">
    <StudioHeader studio="Paper" />
    <main className="maker-studio-main"><div className="studio-intro"><h1>Paper workspace</h1><p>Design a validated net on a 210 × 297 mm sheet.</p></div>
    {state === 'checking' && <p role="status">Checking account…</p>}
    {(state === 'signed-out' || state === 'unavailable') && <PaperPreview />}
    {state === 'available' && <div className="studio-layout">
      <div className="studio-stage paper-stage">
      {view === 'origami' ? <>
        <div className="paper-tools"><button type="button" onClick={() => setView('net')}>Back to paper net</button></div>
        <OrigamiWorkbench />
      </> : <>
      <h2 className="studio-stage-title">Sheet and fold preview</h2>
      <section aria-label="Paper catalogue" className="paper-catalogue">
        {(Object.keys(presets) as PaperFamily[]).map(f => <button key={f} draggable style={{ touchAction: 'none' }} {...touch.handlers(f)}
          onDragStart={e => e.dataTransfer.setData('text/plain', f)} onClick={() => family(f)}>{labels[f]}</button>)}
      </section>
      {touch.ghost}
      <div className="paper-tools">
        <button onClick={history.undo} disabled={!history.canUndo}>Undo</button>
        <button onClick={history.redo} disabled={!history.canRedo}>Redo</button>
        <button onClick={() => setView(view === 'net' ? 'solid' : 'net')}>{view === 'net' ? 'Inspect 3D' : 'Show net'}</button>        <button onClick={() => setView('fold')}>Fold preview</button>
        <button onClick={() => setView('origami')}>Origami guide</button>
        <button onClick={() => setZoom(Math.min(4, zoom * 1.25))}>Zoom in</button>
        <button onClick={() => setZoom(Math.max(.5, zoom / 1.25))}>Zoom out</button>
        <button onClick={() => { setZoom(1); setPan({ x: 0, y: 0 }); }}>Fit sheet</button>
      </div>
      {view === 'net' ? <svg ref={svg} className="paper-board" tabIndex={0} role="application" aria-label="Paper sheet workspace. Arrow keys move the selected net."
        {...pinch}
        viewBox={`${(210-span*210/297)/2+pan.x} ${(297-span)/2+pan.y} ${span*210/297} ${span}`}
        onPointerDown={e => begin(e, 'pan')} onPointerMove={move} onPointerUp={end}
        onPointerCancel={() => { if (drag.current && drag.current.mode !== 'pan') history.preview(drag.current.before); drag.current = null; }}
        onKeyDown={keyboard} onDragOver={e => e.preventDefault()} onDrop={e => {
          e.preventDefault(); if (!svg.current) return;
          const f = e.dataTransfer.getData('text/plain') as PaperFamily;
          if (Object.hasOwn(presets, f)) { const p = svgPoint(svg.current, e.clientX, e.clientY); family(f, snap(p.x), snap(p.y)); }
        }}>
        <defs><pattern id="paper-grid" width="10" height="10" patternUnits="userSpaceOnUse"><path d="M10 0H0V10" fill="none" stroke="#d8dfda" strokeWidth=".3" /></pattern></defs>
        <rect width="210" height="297" fill="#fff" stroke="#65766d" />
        <rect width="210" height="297" fill="url(#paper-grid)" pointerEvents="none" />
        <rect x="5" y="5" width="200" height="287" fill="none" stroke="#91a299" strokeDasharray="2 2" pointerEvents="none" />
        {draft.x === 105 && <line x1="105" x2="105" y1="0" y2="297" stroke="#4386b2" strokeDasharray="2 2" pointerEvents="none"/>}
        {draft.y === 148.5 && <line x1="0" x2="210" y1="148.5" y2="148.5" stroke="#4386b2" strokeDasharray="2 2" pointerEvents="none"/>}
        {displayDesign && bounds && <g transform={`translate(${draft.x} ${draft.y}) rotate(${draft.rotation}) translate(${-(bounds.minX+bounds.maxX)/2} ${-(bounds.minY+bounds.maxY)/2})`}
          onPointerDown={e => begin(e, 'move')} className="paper-net-object">
          {[...displayDesign.net.faces, ...displayDesign.net.tabs].map((face, i) => <polygon key={i}
            points={face.points.map(p => `${p.x},${p.y}`).join(' ')} fill={fits ? '#b7d9c4' : '#f1b6a8'} stroke="#456b55" strokeWidth=".35" />)}
          {displayDesign.net.folds.map((fold, index) => {
            const face = displayDesign.net.faces.find(f=>f.id===fold.faceA)!;
            const names=face.points.length===4?['S','E','N','W']:['A','B','C'];
            const edge=names.indexOf(fold.edgeA), a=face.points[edge], b=face.points[(edge+1)%face.points.length];
            return <line key={index} x1={a.x} y1={a.y} x2={b.x} y2={b.y}
              stroke={step===index+1?'#c15a27':'#315943'} strokeWidth={step===index+1?1:.5} strokeDasharray="2 1"
              onPointerDown={e=>{e.stopPropagation();setStep(index+1);}}><title>Fold {index+1}</title></line>;
          })}
          {displayDesign.net.faces.map(face => { const x = face.points.reduce((s,p)=>s+p.x,0)/face.points.length;
            const y = face.points.reduce((s,p)=>s+p.y,0)/face.points.length;
            return <text key={face.id} x={x} y={y} fontSize={Math.min(width,height)/18} textAnchor="middle">{face.id}</text>; })}
        </g>}
        {displayDesign && selected && <g>
          <path d={`M${draft.x-4} ${draft.y}h8 M${draft.x} ${draft.y-4}v8`} stroke="#28734a" pointerEvents="none" />
          {Object.keys(draft.config.dimensions.parameters).map((field, index) =>
            <circle key={field} aria-label={`Resize ${field}`} cx={draft.x+(index===2?-halfW:halfW)}
              cy={draft.y+(index===1?-halfH:halfH)} r="3" fill="#246b46"
              onPointerDown={e=>begin(e,'resize',field)} />)}
        </g>}
      </svg> : view === 'fold' ? validDesign && <FoldPreview design={validDesign} step={step} setStep={setStep} />        : validDesign && <SolidView design={validDesign} angle={angle} tilt={tilt} />}
      {view === 'solid' && <div className="paper-tools"><label>Rotate <input type="range" min="0" max="360" value={angle} onChange={e=>setAngle(+e.target.value)} /></label>
        <label>Tilt <input type="range" min="-80" max="80" value={tilt} onChange={e=>setTilt(+e.target.value)} /></label></div>}
      <div className="paper-tools"><button onClick={() => commit({ ...draft, rotation: (draft.rotation+90)%360 })}>Rotate 90°</button>
        <button onClick={() => commit({ ...draft, x: 105, y: 148.5 })}>Center net</button></div>
      <p className="studio-stage-status" role="status">{validDesign ? fits ? 'Net fits the sheet.' : 'Net exceeds sheet boundaries.' : 'Validating geometry…'}
        {' '}Position {draft.x}, {draft.y} mm · {draft.rotation}°</p>
      </>}
      </div>
      <aside className="studio-inspector paper-inspector" aria-label="Paper controls">
      {view === 'origami' ? <section><h2>Folding a square</h2><p>Start flat. Use the dashed crease to bring each corner to the centre.</p>
        <p>The guide previews the folds in this session. Return to your paper net to save or export the project.</p></section> : <>
      <fieldset><legend>Dimensions (mm)</legend>{Object.entries(draft.config.dimensions.parameters).map(([key, value]) =>
        <label key={key}>{key}<input type="number" min="1" max="10000" step=".1" value={value}
          onChange={e => dimension(key, e.target.value)} /></label>)}</fieldset>
      {assessment && <section><h2>Print assessment</h2>
        <p>{assessment.layout.status} · A4 portrait · 5 mm margins · one sheet per copy</p>
        {assessment.layout.findings.map(f => <p key={f.code}>{f.message}</p>)}
        {assessment.estimate && <p>Printable area used {Number(assessment.estimate.utilizationPercent).toFixed(1)}% · cut area {Number(assessment.estimate.occupiedAreaMm2).toFixed(1)} mm²</p>}
      </section>}
      {validDesign && <section><h2>Fold stages</h2><div className="paper-tools">
        <button disabled={step === 0} onClick={()=>setStep(step-1)}>Previous fold</button>
        <button disabled={step >= validDesign.instructions.length} onClick={()=>setStep(step+1)}>Next fold</button></div>
        {validDesign.instructions.map(i => <button key={i.index} aria-pressed={step === i.index} onClick={()=>setStep(i.index)}>{i.index}. {i.text}</button>)}
      </section>}
      <section><h2>Save and reopen</h2>
        <label>Project name<input value={name} maxLength={120} disabled={!!project} onChange={e=>setName(e.target.value)} /></label>
        {selectedRevision && project && selectedRevision.version < project.version
          ? <button disabled={busy || saveUnknown} onClick={() => void restoreRevision()}>Restore as new revision</button>
          : <button disabled={!validDesign || busy || saveUnknown || !name.trim()} onClick={()=>void save()}>Save Paper project</button>}
        {saveUnknown && pendingWrite.current && <button disabled={busy}
          onClick={() => { const operation = pendingWrite.current; if (operation) void writeCanvas(operation, true); }}>Check Paper save outcome</button>}
        <label>Project ID<input value={openId} onChange={e=>setOpenId(e.target.value)} /></label>
        <button disabled={busy || saveUnknown || !/^[0-9a-f-]{36}$/.test(openId)} onClick={()=>void open()}>Open Paper project</button>
        <p>Print exports use the validated, automatically centered A4 layout of the saved revision. Canvas positioning is a workspace view.</p>
        <button disabled={!project || busy || savedKey !== canvasKey(draft, step) || assessment?.layout.status !== 'FITS'} onClick={()=>void download('pdf')}>Download PDF</button>
        <button disabled={!project || busy || savedKey !== canvasKey(draft, step) || assessment?.layout.status !== 'FITS'} onClick={()=>void download('svg')}>Download SVG ZIP</button>
        {historyVersions.length > 0 && <div aria-label="Paper revision history"><strong>History</strong>{historyVersions.map(version =>
          <button key={version} disabled={busy || saveUnknown} onClick={() => void openHistory(version)}>Revision {version}</button>)}</div>}
        <button disabled={busy || saveUnknown} onClick={()=>{setProject(null); setSelectedRevision(null); setHistoryVersions([]); setSavedKey(''); setName('Paper design'); commit(initial()); setStep(0);}}>New project</button>
      </section>
      {notice && <p className="studio-feedback" role="status">{notice}</p>}{error && <p className="studio-feedback" role="alert">{error}</p>}
      </>}
      </aside>
    </div>}
    </main></div>;
}
