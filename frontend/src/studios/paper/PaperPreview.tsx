import { useState } from 'react';
import type { PaperDesign, PaperFamily } from '../../api/paperClient';
import { FoldPreview } from './FoldPreview';
import { OrigamiWorkbench } from './OrigamiWorkbench';
import { SolidView } from './SolidView';
import { StudioTemplates } from '../StudioTemplates';
import { canvasPdf, canvasSvg } from './canvasOutput';
import type { CanvasDraft } from './canvasDraft';
import presets from './paper-preview-presets.json';

const designs = presets as unknown as Record<PaperFamily, PaperDesign>;
const models: Array<{ family: PaperFamily; label: string; dimensions: Record<string, string> }> = [
  { family: 'CUBE', label: 'Cube', dimensions: { edge: '25' } },
  { family: 'CUBOID', label: 'Cuboid', dimensions: { width: '30', depth: '20', height: '40' } },
  { family: 'TRIANGULAR_PRISM', label: 'Triangular prism', dimensions: { a: '25', b: '25', c: '25', length: '35' } },
  { family: 'SQUARE_PYRAMID', label: 'Square pyramid', dimensions: { baseEdge: '30', height: '35' } },
];
const paperTemplates = models.map(model => ({ id: model.family, revision: 1, label: model.label, aliases: [],
  inputs: Object.entries(model.dimensions).map(([name, value]) => `${name}: ${value} mm`).join(' · ') }));

/** Read-only, offline preview of fixed, domain-generated designs. No project mutations. */
export function PaperPreview() {
  const [family, setFamily] = useState<PaperFamily>('CUBE');
  const [view, setView] = useState<'net' | 'solid' | 'fold' | 'origami'>('net');
  const [step, setStep] = useState(0);
  const [angle, setAngle] = useState(35);
  const [tilt, setTilt] = useState(25);
  const [message, setMessage] = useState('');
  const model = models.find(item => item.family === family)!;
  const design = designs[family];
  const bounds = design.net.cutBounds;
  const width = bounds.maxX - bounds.minX, height = bounds.maxY - bounds.minY;
  function download(format: 'svg' | 'pdf') {
    const draft: CanvasDraft = { sheet: { width: 210000, height: 297000, top: 5000, right: 5000, bottom: 5000, left: 5000 },
      items: [{ id: 'preview', config: { studio: 'PAPER', modelFamily: family, dimensions: { unit: 'mm', parameters: model.dimensions } },
        centerX: 105000, centerY: 148500, quarterTurns: 0, foldStage: 0, foldDirection: 'MOUNTAIN' }] };
    try {
      const content = format === 'svg' ? canvasSvg(draft, new Map([['preview', design]])) : canvasPdf(draft, new Map([['preview', design]]));
      const url = URL.createObjectURL(new Blob([content], { type: format === 'svg' ? 'image/svg+xml' : 'application/pdf' }));
      const a = document.createElement('a'); a.href = url; a.download = `paper-preview-${family.toLowerCase()}.${format}`; a.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      setMessage('Preview downloaded. Print at actual size and check the sample before cutting.');
    } catch { setMessage('This preview could not be placed on the sample A4 sheet.'); }
  }
  return <section className="paper-preview" aria-label="Paper design preview">
    <div className="paper-preview-intro"><p className="book-eyebrow">Interactive preview</p>
      <h2>Explore paper models</h2><p>Inspect validated preset nets and folding sequences. These previews work locally. Cloud saving and the protected Paper workspace remain unavailable here.</p></div>
    <StudioTemplates templates={paperTemplates} preview onApply={next => { setFamily(next); setStep(0); setMessage(''); }} />
    <div className="paper-preview-models" aria-label="Paper models">{models.map(item =>
      <button type="button" key={item.family} aria-pressed={family === item.family} onClick={() => { setFamily(item.family); setStep(0); setMessage(''); }}>
        <span aria-hidden="true">{item.label === 'Cube' ? '◇' : item.label === 'Cuboid' ? '▱' : item.label === 'Triangular prism' ? '△' : '△'}</span>
        {item.label}</button>)}</div>
    <div className="paper-preview-views" aria-label="Preview view">{([
      ['net','Printable net'], ['solid','3D model'], ['fold','Fold sequence'], ['origami','Origami guide'],
    ] as const).map(([key,label]) => <button type="button" key={key} aria-pressed={view === key}
      onClick={() => { setView(key); setStep(0); }}>{label}</button>)}</div>
    {view === 'net' && <figure className="paper-preview-net">
      <svg role="img" aria-label={model.label + ' validated net'} viewBox={`${bounds.minX-4} ${bounds.minY-4} ${width+8} ${height+8}`}>
        {design.net.faces.map(face => <g key={face.id}><polygon points={face.points.map(p => `${p.x},${p.y}`).join(' ')}
          fill="#f7e6c1" stroke="#a98c5b" strokeWidth=".25"/>
          <text x={face.points.reduce((s,p)=>s+p.x,0)/face.points.length} y={face.points.reduce((s,p)=>s+p.y,0)/face.points.length}
            fontSize={Math.min(width,height)/18} textAnchor="middle" fill="#65502f">{face.id}</text></g>)}
        {design.net.tabs.map((tab,i) => <polygon key={i} points={tab.points.map(p=>`${p.x},${p.y}`).join(' ')}
          fill="#e0ca9e" stroke="#a98c5b" strokeWidth=".25"/>)}
        {design.markings.cutLines.map(line => <line key={line.id} x1={line.start.x} y1={line.start.y} x2={line.end.x} y2={line.end.y} stroke="#51462f" strokeWidth=".45"/>)}
        {design.markings.foldLines.map(line => <line key={line.id} x1={line.start.x} y1={line.start.y} x2={line.end.x} y2={line.end.y}
          stroke="#46738b" strokeWidth=".45" strokeDasharray="1.5 1"/>)}
      </svg><figcaption>Solid lines cut · dashed lines fold · shaded tabs join faces</figcaption>
    </figure>}
    {view === 'solid' && <><SolidView design={design} angle={angle} tilt={tilt}/>
      <div className="paper-tools"><label>Rotate <input type="range" min="0" max="360" value={angle} onChange={e=>setAngle(+e.target.value)}/></label>
        <label>Tilt <input type="range" min="-80" max="80" value={tilt} onChange={e=>setTilt(+e.target.value)}/></label></div></>}
    {view === 'fold' && <FoldPreview key={family} design={design} step={step} setStep={setStep}/>}
    {view === 'origami' && <OrigamiWorkbench/>}
    {view === 'net' && <><div className="paper-tools"><button type="button" onClick={()=>download('svg')}>Download preview SVG</button>
      <button type="button" onClick={()=>download('pdf')}>Download preview PDF</button></div>
      <p>Preset output on A4 at actual size. Check dimensions and fit on a test print. These files are local previews.</p></>}
    {message && <p role="status">{message}</p>}
  </section>;
}
