import { useRef, useState } from 'react';
import type { PointerEvent } from 'react';
import type { PaperConfig, PaperDesign } from '../../api/paperClient';
import { svgPoint, useEditHistory } from '../editHistory';
import { assessCanvasDraft, duplicateCanvasItems, editCanvasItems, projectCanvasPoint, removeCanvasItems } from './canvasDraft';
import type { CanvasDraft } from './canvasDraft';
import { fromCanvasV2, toCanvasV2 } from './canvasV2';
import type { PaperCanvasV2 } from './canvasV2';
import { canvasPdf, canvasSvg } from './canvasOutput';

function configKey(config: PaperConfig) {
  return JSON.stringify([config.modelFamily,config.dimensions.unit,
    Object.entries(config.dimensions.parameters).sort(([a],[b])=>a.localeCompare(b))]);
}

function downloadCanvas(content: string, type: string, name: string) {
  const url=URL.createObjectURL(new Blob([content],{type}));
  const link=document.createElement('a'); link.href=url; link.download=name; link.click();
  setTimeout(()=>URL.revokeObjectURL(url),1000);
}

/** Unmounted local experiment. The caller supplies validated designs for each object. */
export function PaperCanvasExperiment({ initial, designs, catalogue = [] }: { initial: CanvasDraft; designs: ReadonlyMap<string, PaperDesign>;
  catalogue?: Array<{config: PaperConfig; design: PaperDesign}> }) {
  const history=useEditHistory(initial), draft=history.value;
  const [snapshot,setSnapshot]=useState('');
  const known=new Map<string,PaperDesign>();
  for (const item of initial.items) { const design=designs.get(item.id); if (design) known.set(configKey(item.config),design); }
  for (const entry of catalogue) known.set(configKey(entry.config),entry.design);
  const resolved=new Map<string,PaperDesign>();
  for (const item of draft.items) { const design=known.get(configKey(item.config)); if (design) resolved.set(item.id,design); }
  const [selected,setSelected]=useState<Set<string>>(new Set());
  const [message,setMessage]=useState('');
  const [catalogueIndex,setCatalogueIndex]=useState(0);
  const board=useRef<SVGSVGElement>(null);
  const drag=useRef<{before:CanvasDraft;x:number;y:number} | null>(null);
  const findings=assessCanvasDraft(draft,resolved);
  const active=draft.items.filter(item=>selected.has(item.id));
  const maxStage=active.length ? Math.min(...active.map(item=>resolved.get(item.id)?.instructions.length ?? 0)) : 0;
  function begin(e: PointerEvent<SVGElement>, id: string) {
    if (e.button!==0 || !board.current) return;
    e.stopPropagation();
    if (e.shiftKey) { setSelected(old=>{const next=new Set(old); if(next.has(id)) next.delete(id); else next.add(id); return next;}); return; }
    const p=svgPoint(board.current,e.clientX,e.clientY);
    setSelected(old=>old.has(id)?old:new Set([id]));
    drag.current={before:draft,x:p.x,y:p.y}; board.current.setPointerCapture(e.pointerId);
  }
  function move(e: PointerEvent<SVGSVGElement>) {
    if (!drag.current || !board.current) return;
    const d=drag.current, p=svgPoint(board.current,e.clientX,e.clientY);
    const dx=Math.round((p.x-d.x)*2)*500, dy=Math.round((p.y-d.y)*2)*500;
    history.preview(editCanvasItems(d.before,selected,i=>({...i,centerX:i.centerX+dx,centerY:i.centerY+dy})));
  }
  function end(cancel=false) {
    if (!drag.current) return;
    const before=drag.current.before; drag.current=null;
    if (cancel || assessCanvasDraft(history.current.current,resolved).length) { history.preview(before); setMessage('Move cancelled.'); }
    else history.finish(before);
  }
  function apply(next: CanvasDraft, geometry = resolved) {
    try {
      if (assessCanvasDraft(next,geometry).length) { setMessage('Placement is invalid.'); return false; }
      history.commit(next); setMessage('Layout updated.'); return true;
    } catch { setMessage('Layout cannot be changed.'); return false; }
  }
  const edit=(fn: Parameters<typeof editCanvasItems>[2])=>apply(editCanvasItems(draft,selected,fn));
  return <section aria-label="Paper canvas experiment">
    <div>
      {catalogue.length>0 && <><select aria-label="Paper model" value={catalogueIndex} onChange={e=>setCatalogueIndex(+e.target.value)}>
        {catalogue.map((entry,index)=><option key={index} value={index}>{entry.config.modelFamily}</option>)}
      </select><button onClick={()=>{
        const entry=catalogue[catalogueIndex]; if (!entry) return;
        const id=crypto.randomUUID(), geometry=new Map(resolved); geometry.set(id,entry.design);
        const next={...draft,items:[...draft.items,{id,config:entry.config,centerX:Math.round(draft.sheet.width/2),
          centerY:Math.round(draft.sheet.height/2),quarterTurns:0,foldStage:0,foldDirection:'MOUNTAIN' as const}]};
        if (apply(next,geometry)) setSelected(new Set([id]));
      }}>Add model</button></>}
      <button onClick={history.undo} disabled={!history.canUndo}>Undo</button>
      <button onClick={history.redo} disabled={!history.canRedo}>Redo</button>
      <button disabled={!active.length} onClick={()=>edit(i=>({...i,quarterTurns:(i.quarterTurns+1)%4}))}>Rotate selection</button>
      <label>Fold stage <select disabled={!active.length} value={active[0]?.foldStage ?? 0}
        onChange={e=>edit(i=>({...i,foldStage:+e.target.value}))}>
        {Array.from({length:maxStage+1},(_,index)=><option key={index} value={index}>{index}</option>)}
      </select></label>
      <label>Fold direction <select disabled={!active.length} value={active[0]?.foldDirection ?? 'MOUNTAIN'}
        onChange={e=>edit(i=>({...i,foldDirection:e.target.value as 'MOUNTAIN'|'VALLEY'}))}>
        <option value="MOUNTAIN">Mountain</option><option value="VALLEY">Valley</option>
      </select></label>
      <button disabled={!selected.size} onClick={()=>apply({...draft,items:[...draft.items.filter(i=>!selected.has(i.id)),
        ...draft.items.filter(i=>selected.has(i.id))]})}>Bring selection forward</button>
      <button disabled={!active.length} onClick={()=>{
        const originals=active;
        const offset=Math.ceil(Math.max(...originals.map(i=>{
          const b=resolved.get(i.id)!.net.cutBounds;
          return (i.quarterTurns%2 ? b.maxY-b.minY : b.maxX-b.minX)*1000;
        })))+1000;
        const copies=duplicateCanvasItems(draft,selected,()=>crypto.randomUUID(),offset,0);
        const geometry=new Map(resolved), added=copies.items.slice(draft.items.length);
        added.forEach((item,index)=>geometry.set(item.id,resolved.get(originals[index].id)!));
        if (apply(copies,geometry)) setSelected(new Set(added.map(i=>i.id)));
      }}>Duplicate selection</button>
      <button disabled={!selected.size || selected.size===draft.items.length} onClick={()=>{apply(removeCanvasItems(draft,selected));setSelected(new Set());}}>Delete selection</button>
    </div>
    <details>
      <summary>Local V2 snapshot and exports</summary>
      <label>V2 snapshot<textarea value={snapshot} onChange={e=>setSnapshot(e.target.value)} /></label>
      <button onClick={()=>{setSnapshot(JSON.stringify(toCanvasV2(draft),null,2)); setMessage('Snapshot captured.');}}>Capture snapshot</button>
      <button onClick={()=>{
        try {
          const next=fromCanvasV2(JSON.parse(snapshot) as PaperCanvasV2), geometry=new Map<string,PaperDesign>();
          for (const item of next.items) { const design=known.get(configKey(item.config)); if (!design) throw new Error('Unknown model'); geometry.set(item.id,design); }
          apply(next,geometry);
        } catch { setMessage('Snapshot cannot be restored with the available models.'); }
      }}>Restore snapshot</button>
      <button disabled={!!findings.length} onClick={()=>downloadCanvas(canvasSvg(draft,resolved),'image/svg+xml','paper-layout.svg')}>Export SVG</button>
      <button disabled={!!findings.length} onClick={()=>downloadCanvas(canvasPdf(draft,resolved),'application/pdf','paper-layout.pdf')}>Export PDF</button>
    </details>
    <svg ref={board} role="application" aria-label="Experimental Paper canvas" tabIndex={0}
      style={{width:'100%',height:'60vh',touchAction:'none',background:'#e4ebe4'}}
      viewBox={`0 0 ${draft.sheet.width/1000} ${draft.sheet.height/1000}`}
      onPointerMove={move} onPointerUp={()=>end()} onPointerCancel={()=>end(true)}
      onKeyDown={e=>{
        const delta:Record<string,[number,number]>={ArrowLeft:[-500,0],ArrowRight:[500,0],ArrowUp:[0,-500],ArrowDown:[0,500]};
        if (delta[e.key] && selected.size) { e.preventDefault(); const [x,y]=delta[e.key]; edit(i=>({...i,centerX:i.centerX+x,centerY:i.centerY+y})); }
      }}>
      <rect width={draft.sheet.width/1000} height={draft.sheet.height/1000} fill="white" />
      <rect x={draft.sheet.left/1000} y={draft.sheet.top/1000} width={(draft.sheet.width-draft.sheet.left-draft.sheet.right)/1000}
        height={(draft.sheet.height-draft.sheet.top-draft.sheet.bottom)/1000} fill="none" stroke="#7b927e" strokeDasharray="2 2" />
      {draft.items.map(item=>{const design=resolved.get(item.id)!; const invalid=findings.some(f=>f.id===item.id||f.otherId===item.id);
        return <g key={item.id} onPointerDown={e=>begin(e,item.id)}>
          {[...design.net.faces,...design.net.tabs].map((face,index)=><polygon key={index}
            points={face.points.map(p=>{const q=projectCanvasPoint(item,design,p);return `${q.x},${q.y}`;}).join(' ')}
            fill={invalid?'#efaaa0':selected.has(item.id)?'#92cba5':'#c7dfce'} stroke={selected.has(item.id)?'#175f35':'#577760'} strokeWidth=".5"/>)}
          {(['cutLines','foldLines'] as const).flatMap(kind=>(design.markings?.[kind] ?? []).map(line=>{
            const a=projectCanvasPoint(item,design,line.start), b=projectCanvasPoint(item,design,line.end);
            return <line key={kind+line.id} x1={a.x} y1={a.y} x2={b.x} y2={b.y} pointerEvents="none"
              stroke={kind==='foldLines'?'#56758a':'#222'} strokeWidth=".2" strokeDasharray={kind==='foldLines'?'1 1':undefined}/>;
          }))}
        </g>;
      })}
    </svg><p role="status">{message || (findings.length?'Invalid placement':'Layout fits')}</p>
  </section>;
}
