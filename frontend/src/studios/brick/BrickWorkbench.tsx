import { useEffect, useRef, useState } from 'react';
import type { DragEvent, PointerEvent } from 'react';
import type { BrickCalculation, BrickPart } from '../../api/brickClient';
import type { DraftPlacement } from './brickScene';
import { svgPoint, useEditHistory } from '../editHistory';
import { useTouchDrag } from '../useTouchDrag';
import { usePinchZoom } from '../usePinchZoom';
import { BrickPartThumbnail } from './BrickPartThumbnail';

type Point = { x: number; y: number };
type Axis = { x: number; y: number; z: number };
const turn = (x: number, y: number, n: number): [number, number] => {
  switch ((n % 4 + 4) % 4) { case 1: return [-y,x]; case 2: return [-x,-y]; case 3: return [y,-x]; default: return [x,y]; }
};

export function BrickWorkbench({ placements, parts, onChange, disabled, result }: {
  placements: DraftPlacement[]; parts: BrickPart[]; onChange: (p: DraftPlacement[]) => void; disabled: boolean; result: BrickCalculation | null;
}) {
  const history = useEditHistory(placements, onChange, !disabled);
  useEffect(() => { history.preview(placements); }, [placements, history.preview]);
  const [selected, setSelected] = useState<string[]>([]);
  const [camera, setCamera] = useState(0);
  const [zoom, setZoom] = useState(1);
  const [pan, setPan] = useState({ x: 0, y: 0 });
  const [partCode, setPartCode] = useState('unit');
  const [color, setColor] = useState('red');
  const [rotation, setRotation] = useState(0);
  const [layer, setLayer] = useState(0);
  const [stage, setStage] = useState(0);
  const [ghost, setGhost] = useState<DraftPlacement[] | null>(null);
  const [message, setMessage] = useState('');
  const svg = useRef<SVGSVGElement>(null);
  const drag = useRef<{ id: string; start: Point; original: DraftPlacement[]; pan: Point; mode: 'move'|'pan' } | null>(null);
  const pinch = usePinchZoom(zoom, setZoom, () => { drag.current=null; setGhost(null); });
  const project = (x: number, y: number, z: number): Point => {
    const [u,v] = turn(x-4.5,y-4.5,camera);
    return { x: 400 + (u-v)*23, y: 235 + (u+v)*13 - z*22 };
  };
  function grid(p: Point, z: number): Point {
    const u=(p.x-400)/23, v=(p.y-235+z*22)/13;
    const [x,y]=turn((u+v)/2,(v-u)/2,-camera);
    return { x: Math.round(x+4.5), y: Math.round(y+4.5) };
  }
  function pointer(e: { clientX: number; clientY: number }) {
    const p=svgPoint(svg.current!,e.clientX,e.clientY);
    return { x:(p.x-pan.x-400)/zoom+400, y:(p.y-pan.y-240)/zoom+240 };
  }
  function valid(items: DraftPlacement[]) {
    const boxes = items.map(p => {
      const part=parts.find(t=>t.partCode===p.partCode);
      if (!part) return null;
      const swap=Number(p.rotationCode)%180!==0;
      return { x:Number(p.x), y:Number(p.y), z:Number(p.z), w:swap?part.sizeY:part.sizeX,
        d:swap?part.sizeX:part.sizeY, h:part.sizeZ };
    });
    if (boxes.some(b=>!b || ![b.x,b.y,b.z].every(Number.isSafeInteger) || b.x<0 || b.y<0 || b.z<0 || b.x+b.w>10 || b.y+b.d>10 || b.z+b.h>12)) return false;
    for (let i=0;i<boxes.length;i++) for (let j=i+1;j<boxes.length;j++) {
      const a=boxes[i]!, b=boxes[j]!;
      if (a.x<b.x+b.w && a.x+a.w>b.x && a.y<b.y+b.d && a.y+a.d>b.y && a.z<b.z+b.h && a.z+a.h>b.z) return false;
    }
    return true;
  }
  function apply(next: DraftPlacement[]) {
    if (!valid(next)) { setMessage('Placement overlaps another part or exceeds the grid.'); return; }
    history.preview(placements); history.commit(next); onChange(next); setMessage('Placement updated.');
  }
  function add(code: string, x: number, y: number, z = layer) {
    const part=parts.find(p=>p.partCode===code);
    if (!part) return;
    const item: DraftPlacement={ placementId:crypto.randomUUID(), partCode:code,
      color:code===partCode && part.colors.includes(color) ? color : part.colors[0],
      x:String(x), y:String(y), z:String(z), rotationCode:String(code===partCode && part.rotations.includes(rotation) ? rotation : part.rotations[0]) };
    if (!valid([...placements,item])) { setMessage('Cannot place this part here. Choose a free grid location.'); return; }
    apply([...placements,item]); setSelected([item.placementId]);
  }
  const chosenPart = parts.find(p => p.partCode === partCode) ?? parts[0];
  const singleSelection = selected.length === 1 ? placements.find(p => p.placementId === selected[0]) : undefined;
  function choosePart(part: BrickPart) {
    setPartCode(part.partCode);
    setColor(part.colors.includes(color) ? color : part.colors[0]);
    setRotation(part.rotations.includes(rotation) ? rotation : part.rotations[0]);
  }
  function addSelected() {
    if (!chosenPart) return;
    const locations = Array.from({ length: 100 }, (_, i) => ({ x: i % 10, y: Math.floor(i / 10) }))
      .sort((a,b) => (Math.abs(a.x-4)+Math.abs(a.y-4))-(Math.abs(b.x-4)+Math.abs(b.y-4)));
    for (const p of locations) {
      const item: DraftPlacement = { placementId: crypto.randomUUID(), partCode: chosenPart.partCode,
        color: chosenPart.colors.includes(color) ? color : chosenPart.colors[0], x:String(p.x), y:String(p.y),
        z:String(layer), rotationCode:String(chosenPart.rotations.includes(rotation) ? rotation : chosenPart.rotations[0]) };
      if (valid([...placements,item])) { apply([...placements,item]); setSelected([item.placementId]); return; }
    }
    setMessage('No free space on this layer for the selected part.');
  }
  function editSelected(patch: Partial<DraftPlacement>) {
    if (!singleSelection) return false;
    const next = placements.map(p => p.placementId === singleSelection.placementId ? { ...p, ...patch } : p);
    if (!valid(next)) { setMessage('Placement overlaps another part or exceeds the grid.'); return false; }
    apply(next); return true;
  }
  function selectedEdit(action: 'rotate'|'duplicate'|'delete') {
    if (!selected.length) return;
    if (action==='delete') { apply(placements.filter(p=>!selected.includes(p.placementId))); setSelected([]); }
    if (action==='rotate') apply(placements.map(p=>{
      if (!selected.includes(p.placementId)) return p;
      const rotations=parts.find(t=>t.partCode===p.partCode)?.rotations ?? [0];
      const i=rotations.indexOf(Number(p.rotationCode));
      return {...p,rotationCode:String(rotations[(i+1)%rotations.length])};
    }));
    if (action==='duplicate') {
      const copies=placements.filter(p=>selected.includes(p.placementId)).map(p=>({...p,placementId:crypto.randomUUID(),x:String(Number(p.x)+1)}));
      if (valid([...placements,...copies])) { apply([...placements,...copies]); setSelected(copies.map(p=>p.placementId)); }
      else setMessage('No free space to duplicate to the right.');
    }
  }
  function start(e: PointerEvent<SVGElement>, id: string) {
    if (disabled || visibleStage || !svg.current || e.button!==0) return;
    e.stopPropagation();
    if (e.shiftKey) { setSelected(old=>old.includes(id)?old.filter(v=>v!==id):[...old,id]); return; }
    setSelected([id]);
    drag.current={id,start:pointer(e),original:placements,pan,mode:'move'};
    svg.current.setPointerCapture(e.pointerId);
  }
  function move(e: PointerEvent<SVGSVGElement>) {
    if (!drag.current) return;
    const d=drag.current;
    if (d.mode==='pan') { const p=svgPoint(svg.current!,e.clientX,e.clientY);
      setPan({x:d.pan.x+p.x-d.start.x,y:d.pan.y+p.y-d.start.y}); return; }
    const item=d.original.find(p=>p.placementId===d.id)!;
    const a=grid(d.start,Number(item.z)), b=grid(pointer(e),Number(item.z));
    const next=d.original.map(p=>p.placementId===d.id?{...p,x:String(Number(item.x)+b.x-a.x),y:String(Number(item.y)+b.y-a.y)}:p);
    setGhost(next); setMessage(valid(next)?'Placement available.':'Placement is invalid.');
  }
  function end() {
    if (drag.current?.mode==='move' && ghost) { if (valid(ghost)) apply(ghost); else setMessage('Move cancelled.'); }
    drag.current=null; setGhost(null);
  }
  function undo() { history.undo(); setSelected([]); }
  function redo() { history.redo(); setSelected([]); }
  function drop(e: DragEvent<SVGSVGElement>) {
    e.preventDefault(); const code=e.dataTransfer.getData('text/plain'); const p=grid(pointer(e),layer); add(code,p.x,p.y);
  }
  const touch = useTouchDrag((code, target, x, y) => {
    if (disabled || !svg.current?.contains(target)) return;
    const p = grid(pointer({ clientX: x, clientY: y }), layer); add(code, p.x, p.y);
  });
  const visibleStage = result?.status === 'READY' && stage > 0 && stage <= result.stages.length ? stage : 0;
  const visibleIds = visibleStage ? new Set(result!.stages.filter(s => s.number <= visibleStage).flatMap(s => s.placementIds)) : null;
  const newIds = visibleStage ? new Set(result!.stages.find(s => s.number === visibleStage)?.placementIds ?? []) : null;
  const items=(ghost??placements).filter(p => !visibleIds || visibleIds.has(p.placementId));
  const boxes=items.flatMap(p=>{
    const part=parts.find(t=>t.partCode===p.partCode);
    if (!part) return [];
    const swap=Number(p.rotationCode)%180!==0;
    const x=Number(p.x), y=Number(p.y), z=Number(p.z), w=swap?part.sizeY:part.sizeX, d=swap?part.sizeX:part.sizeY, h=part.sizeZ;
    if (![x,y,z].every(Number.isFinite)) return [];
    const corners: Axis[]=[{x,y,z},{x:x+w,y,z},{x:x+w,y:y+d,z},{x,y:y+d,z},
      {x,y,z:z+h},{x:x+w,y,z:z+h},{x:x+w,y:y+d,z:z+h},{x,y:y+d,z:z+h}];
    const points=corners.map(c=>project(c.x,c.y,c.z));
    const depth=corners.reduce((s,c)=>{const [u,v]=turn(c.x-4.5,c.y-4.5,camera); return s+u+v+c.z*.5;},0)/8;
    const sides = camera%4===0?[[1,2,6,5],[3,2,6,7]]:camera%4===1?[[0,1,5,4],[1,2,6,5]]:
      camera%4===2?[[0,1,5,4],[0,3,7,4]]:[[0,3,7,4],[3,2,6,7]];
    const studs = Array.from({ length: w * d }, (_, i) => project(x + i % w + .5, y + Math.floor(i / w) + .5, z + h));
    return [{p,points,depth,faces:[...sides,[4,5,6,7]],studs}];
  }).sort((a,b)=>a.depth-b.depth);
  return <section className="brick-workbench" aria-label="Interactive brick construction">
    <h2>Construction workspace</h2>
    <div className="brick-part-picker" aria-label="Choose a component">
      {parts.map(part => <button type="button" key={part.partCode} disabled={disabled}
        aria-pressed={chosenPart?.partCode === part.partCode} onClick={() => choosePart(part)}
        draggable={!disabled} {...touch.handlers(part.partCode)} onDragStart={e => e.dataTransfer.setData('text/plain', part.partCode)}>
        <BrickPartThumbnail part={part} color={color} /><strong>{part.partCode}</strong>
        <span>{part.sizeX} × {part.sizeY} × {part.sizeZ}</span>
      </button>)}
    </div>
    {chosenPart && <div className="brick-chosen-part">
      <BrickPartThumbnail part={chosenPart} color={color} />
      <div><strong>{chosenPart.partCode}</strong><p>{chosenPart.sizeX} × {chosenPart.sizeY} × {chosenPart.sizeZ} grid units</p></div>
      <label>Color <select value={chosenPart.colors.includes(color) ? color : chosenPart.colors[0]} disabled={disabled}
        onChange={e => setColor(e.target.value)}>{chosenPart.colors.map(c => <option key={c}>{c}</option>)}</select></label>
      <label>Rotation <select value={chosenPart.rotations.includes(rotation) ? rotation : chosenPart.rotations[0]} disabled={disabled}
        onChange={e => setRotation(Number(e.target.value))}>{chosenPart.rotations.map(r => <option key={r} value={r}>{r}°</option>)}</select></label>
      <label>Layer <input type="number" min="0" max="11" value={layer} disabled={disabled}
        onChange={e => setLayer(Math.max(0,Math.min(11,Math.floor(+e.target.value))))}/></label>
      <button type="button" onClick={addSelected} disabled={disabled}>Add selected part</button>
    </div>}
    {touch.ghost}
    <svg ref={svg} viewBox="0 0 800 480" className="brick-workbench-board" tabIndex={0} role="application"
      {...pinch}
      aria-label="Interactive isometric construction grid"
      onDragOver={e=>e.preventDefault()} onDrop={drop} onPointerMove={move} onPointerUp={end}
      onPointerCancel={()=>{drag.current=null;setGhost(null);}}
      onPointerDown={e=>{if(e.button!==0)return; const p=svgPoint(svg.current!,e.clientX,e.clientY);
        drag.current={id:'',start:p,original:placements,pan,mode:'pan'}; svg.current!.setPointerCapture(e.pointerId);}}
      onKeyDown={e=>{
        if ((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==='z') { e.preventDefault(); e.stopPropagation(); if(e.shiftKey)redo();else undo(); return; }
        if(e.key==='Delete'){e.preventDefault();selectedEdit('delete');return;}
        const delta: Record<string,[number,number]>={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,-1],ArrowDown:[0,1]};
        if(delta[e.key] && selected.length){e.preventDefault();const [x,y]=delta[e.key];
          apply(placements.map(p=>selected.includes(p.placementId)?{...p,x:String(+p.x+x),y:String(+p.y+y)}:p));}
      }}>
      <g transform={`translate(${pan.x} ${pan.y}) translate(400 240) scale(${zoom}) translate(-400 -240)`}>
        {Array.from({length:11},(_,i)=>[[project(i-.5,-.5,0),project(i-.5,9.5,0)],[project(-.5,i-.5,0),project(9.5,i-.5,0)]])
          .flatMap((lines,i)=>lines.map(([a,b],j)=><line key={`${i}-${j}`} x1={a.x} y1={a.y} x2={b.x} y2={b.y} stroke="#9baea5" strokeWidth="1"/>))}
        {boxes.map(({p,points,faces,studs})=><g key={p.placementId} onPointerDown={e=>start(e,p.placementId)} className="brick-workbench-part"
          role="button" tabIndex={disabled || visibleStage ? -1 : 0}
          aria-label={`Select ${p.partCode} at X ${p.x}, Y ${p.y}, Z ${p.z}`}
          aria-pressed={selected.includes(p.placementId)}
          onKeyDown={e => { if (!disabled && !visibleStage && (e.key === 'Enter' || e.key === ' ')) {
            e.preventDefault(); e.stopPropagation(); setSelected([p.placementId]);
          } }}>
          <title>{p.partCode} at {p.x}, {p.y}, {p.z}</title>
          {faces.map((face,i)=><polygon key={i} points={face.map(n=>`${points[n].x},${points[n].y}`).join(' ')}
            fill={(p.color==='blue'?['#477cb9','#37659d','#91b7e4']:['#bd6250','#984b3e','#e99580'])[i]}
            stroke={selected.includes(p.placementId)?'#ffe045':newIds?.has(p.placementId)?'#2176e0':'#36473d'}
            strokeWidth={selected.includes(p.placementId)||newIds?.has(p.placementId)?3:1}/>)}
          {studs.map((s,i)=><ellipse key={i} cx={s.x} cy={s.y} rx={6.5} ry={3.5}
            fill={p.color==='blue'?'#91b7e4':'#e99580'} stroke="#536359" strokeWidth=".8" pointerEvents="none"/>)}
        </g>)}
      </g>
    </svg>
    {singleSelection && <fieldset className="brick-selection-controls" disabled={disabled}>
      <legend>Selected part</legend>
      <label>Part size <select value={singleSelection.partCode} onChange={e => {
        const part = parts.find(p => p.partCode === e.target.value);
        if (part) editSelected({ partCode: part.partCode, color: part.colors.includes(singleSelection.color) ? singleSelection.color : part.colors[0],
          rotationCode: part.rotations.includes(Number(singleSelection.rotationCode)) ? singleSelection.rotationCode : String(part.rotations[0]) });
      }}>{parts.map(p => <option key={p.partCode} value={p.partCode}>{p.partCode} · {p.sizeX} × {p.sizeY} × {p.sizeZ}</option>)}</select></label>
      <label>Color <select value={singleSelection.color} onChange={e => editSelected({ color: e.target.value })}>
        {(parts.find(p => p.partCode === singleSelection.partCode)?.colors ?? []).map(c => <option key={c}>{c}</option>)}
      </select></label>
      <label>Rotation <select value={singleSelection.rotationCode} onChange={e => editSelected({ rotationCode: e.target.value })}>
        {(parts.find(p => p.partCode === singleSelection.partCode)?.rotations ?? []).map(r => <option key={r} value={r}>{r}°</option>)}
      </select></label>
      {(['x','y','z'] as const).map(axis => <label key={axis}>{axis.toUpperCase()} position
        <input type="number" min="0" step="1" key={`${singleSelection.placementId}-${axis}-${singleSelection[axis]}`}
          defaultValue={singleSelection[axis]} onBlur={e => {
            const value = e.currentTarget.value;
            if (value === '' || !editSelected({ [axis]: value })) e.currentTarget.value = singleSelection[axis];
          }} onKeyDown={e => { if (e.key === 'Enter') { e.preventDefault(); e.currentTarget.blur(); } }} />
      </label>)}
    </fieldset>}
    <div className="workbench-tools">
      <button type="button" onClick={()=>selectedEdit('rotate')} disabled={!selected.length || disabled}>Rotate part</button>
      <button type="button" onClick={()=>selectedEdit('duplicate')} disabled={!selected.length || disabled}>Duplicate part</button>
      <button type="button" onClick={()=>selectedEdit('delete')} disabled={!selected.length || disabled}>Delete part</button>
      <button type="button" onClick={undo} disabled={!history.canUndo || disabled}>Undo placement</button>
      <button type="button" onClick={redo} disabled={!history.canRedo || disabled}>Redo placement</button>
      <button type="button" onClick={()=>setCamera((camera+1)%4)}>Rotate camera</button>
      <button type="button" onClick={()=>setZoom(Math.min(3,zoom*1.25))}>Zoom in</button>
      <button type="button" onClick={()=>setZoom(Math.max(.5,zoom/1.25))}>Zoom out</button>
      <button type="button" onClick={()=>{setZoom(1);setPan({x:0,y:0});}}>Fit grid</button>
    </div>
    <p>Selected {placements.filter(p=>selected.includes(p.placementId)).map(p=>`${p.partCode} (${p.x}, ${p.y}, ${p.z}), ${p.rotationCode}°`).join(' · ') || 'none'}. Shift-click to select multiple parts.</p>
    {result?.status === 'READY' && <div className="workbench-tools" aria-label="Construction stages">
      <label>Stage <select aria-label="Stage" value={visibleStage} onChange={e => setStage(+e.target.value)}>
        <option value={0}>Complete structure</option>
        {result.stages.map(s => <option key={s.number} value={s.number}>Stage {s.number}</option>)}
      </select></label>
      <button type="button" disabled={visibleStage <= 1} onClick={() => setStage(visibleStage-1)}>Previous stage</button>
      <button type="button" disabled={visibleStage >= result.stages.length} onClick={() => setStage(visibleStage+1)}>Next stage</button>
    </div>}
    {selected.length === 1 && <p>{parts.find(p => p.partCode === placements.find(v => v.placementId === selected[0])?.partCode)?.description}</p>}
    <p role="status">{message}</p>
  </section>;
}

