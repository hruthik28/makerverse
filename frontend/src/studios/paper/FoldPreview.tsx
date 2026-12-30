import { useMemo, useRef, useState } from 'react';
import type { PaperDesign } from '../../api/paperClient';
import { foldedFaces } from './foldGeometry';

export function FoldPreview({ design, step, setStep }: { design: PaperDesign; step: number; setStep: (n: number) => void }) {
  const [fraction,setFraction]=useState(1);
  const [valley,setValley]=useState(false);
  const [camera,setCamera]=useState({a:35,t:30});
  const drag=useRef<{x:number;y:number;a:number;t:number}|null>(null);
  const faces=useMemo(()=>{
    try { return foldedFaces(design,step,fraction,valley); }
    catch { return null; }
  },[design,step,fraction,valley]);
  if (!faces) return <p role="alert">The folded preview could not be matched to the generated solid.</p>;
  const a=camera.a*Math.PI/180,t=camera.t*Math.PI/180;
  const points=faces.flatMap(f=>f.points);
  const center=[0,1,2].map(i=>points.reduce((s,p)=>s+p[i],0)/points.length);
  const projected=faces.map(f=>({id:f.id,points:f.points.map(p=>{
    const x=p[0]-center[0],y=p[1]-center[1],z=p[2]-center[2];
    const u=x*Math.cos(a)-y*Math.sin(a),v=x*Math.sin(a)+y*Math.cos(a);
    return [u,v*Math.sin(t)-z*Math.cos(t),v*Math.cos(t)+z*Math.sin(t)];
  })})).sort((l,r)=>l.points.reduce((s,p)=>s+p[2],0)/l.points.length-r.points.reduce((s,p)=>s+p[2],0)/r.points.length);
  const extent=Math.max(1,...projected.flatMap(f=>f.points.flatMap(p=>[Math.abs(p[0]),Math.abs(p[1])])))*1.15;
  return <section><h2>Interactive fold preview</h2>
    <p>Drag the preview to inspect the folds. Fold direction is a visual exploration of the generated hinge tree.</p>
    <svg className="paper-board" role="img" aria-label="Interactive folded net" viewBox={`${-extent} ${-extent} ${extent*2} ${extent*2}`}
      onPointerDown={e=>{drag.current={x:e.clientX,y:e.clientY,...camera};e.currentTarget.setPointerCapture(e.pointerId);}}
      onPointerMove={e=>{if(drag.current){const d=drag.current;setCamera({a:d.a+e.clientX-d.x,t:Math.max(-85,Math.min(85,d.t+e.clientY-d.y))});}}}
      onPointerUp={()=>{drag.current=null;}} onPointerCancel={()=>{drag.current=null;}}>
      {projected.map((f,i)=><polygon key={f.id} points={f.points.map(p=>p.slice(0,2).join(',')).join(' ')}
        fill={['#86b99b','#a2cbb3','#c4dfce'][i%3]} stroke="#385d46" strokeWidth={extent/180}/>)}
    </svg>
    <div className="paper-tools">
      <button onClick={()=>{setStep(Math.max(0,step-1));setFraction(1);}} disabled={step===0}>Previous stage</button>
      <button onClick={()=>{setStep(Math.min(design.net.folds.length,step+1));setFraction(1);}} disabled={step===design.net.folds.length}>Next stage</button>
      <button aria-pressed={!valley} onClick={()=>setValley(false)}>Mountain view</button>
      <button aria-pressed={valley} onClick={()=>setValley(true)}>Valley view</button>
    </div>
    <label>Next hinge angle <input type="range" min="0" max="1" step=".05" value={fraction}
      onChange={e=>setFraction(+e.target.value)} /></label>
    <label>Camera rotation <input type="range" min="-180" max="180" value={camera.a}
      onChange={e=>setCamera({...camera,a:+e.target.value})}/></label>
    <label>Camera tilt <input type="range" min="-85" max="85" value={camera.t}
      onChange={e=>setCamera({...camera,t:+e.target.value})}/></label>
  </section>;
}
