import { useEffect, useRef, useState } from 'react';
import type { BookCalculation } from '../../api/bookClient';
import { useEditHistory } from '../editHistory';
import { useTouchDrag } from '../useTouchDrag';

export function BookPageWorkspace({ count, result, order, onOrder }: {
  count: number; result: BookCalculation | null; order: number[]; onOrder: (order: number[]) => void;
}) {
  const history = useEditHistory(order, onOrder);
  const [selected, setSelected] = useState(1);
  const [signature, setSignature] = useState(1);
  const [sheet, setSheet] = useState(1);
  const [side, setSide] = useState<'FRONT'|'BACK'>('FRONT');
  const [dragged, setDragged] = useState<number | null>(null);
  const [message, setMessage] = useState('');
  const workspace = useRef<HTMLDivElement>(null);
  const touch = useTouchDrag((id, target) => {
    const tile = target.closest<HTMLElement>('[data-page-id]');
    if (tile && workspace.current?.contains(tile)) reorder(Number(id), Number(tile.dataset.pageId));
  });
  useEffect(() => { history.preview(order); }, [order, history.preview]);
  function reorder(id: number, target: number) {
    const next=[...order], from=next.indexOf(id), to=next.indexOf(target);
    if (from<0 || to<0 || from===to) return;
    next.splice(from,1); next.splice(to,0,id);
    history.preview(order); history.commit(next); onOrder(next); setSelected(id);
    setMessage('Page moved to document position '+(to+1)+'.');
  }
  function navigate(id: number) {
    setSelected(id);
    const number=id;
    for (const sig of result?.design.imposition.signatures ?? []) for (const sh of sig.sheets)
      for (const sd of sh.sides) if (sd.slots.some(s=>s.pageNumber===number)) {
        setSignature(sig.index); setSheet(sh.index); setSide(sd.name); return;
      }
  }
  const signatures = result?.design.imposition.signatures ?? [];
  const sig=signatures.find(s=>s.index===signature) ?? signatures[0];
  const sh=sig?.sheets.find(s=>s.index===sheet) ?? sig?.sheets[0];
  const sd=sh?.sides.find(s=>s.name===side);
  const marks = result?.design.marks.filter(mark => mark.signatureIndex === sig?.index && mark.sheetIndex === sh?.index && mark.side === side) ?? [];
  return <section className="book-calc-card book-page-workspace" aria-label="Interactive document workspace">
    <h2>Document workspace</h2>
    <p>Drag pages to reorder the document. Sheet positions follow the calculated imposition.</p>
    <div className="workbench-tools">
      <button type="button" disabled={!history.canUndo} onClick={()=>{history.undo();}}>Undo page move</button>
      <button type="button" disabled={!history.canRedo} onClick={()=>{history.redo();}}>Redo page move</button>
      <button type="button" disabled={order.indexOf(selected)<=0} onClick={()=>reorder(selected,order[order.indexOf(selected)-1])}>Move page earlier</button>
      <button type="button" disabled={order.indexOf(selected)>=order.length-1} onClick={()=>reorder(selected,order[order.indexOf(selected)+1])}>Move page later</button>
    </div>
    <div ref={workspace} className="book-page-tiles" aria-label="Document pages">
      {order.slice(0,count).map((id,index)=><button type="button" key={id} draggable data-page-id={id} style={{ touchAction: 'none' }} {...touch.handlers(String(id))} aria-pressed={selected===id}
        onDragStart={e=>{setDragged(id);e.dataTransfer.setData('text/plain',String(id));}}
        onDragEnd={()=>setDragged(null)} onDragOver={e=>e.preventDefault()}
        onDrop={e=>{e.preventDefault();if(dragged!==null)reorder(dragged,id);setDragged(null);}}
        onClick={()=>navigate(id)} onKeyDown={e=>{
          if(e.altKey && (e.key==='ArrowLeft'||e.key==='ArrowRight')) {
            e.preventDefault(); const target=order[index+(e.key==='ArrowLeft'?-1:1)]; if(target!==undefined)reorder(id,target);
          }
        }}>Page {id}<small>Position {index+1}</small></button>)}
    </div>
    {touch.ghost}
    {result && <><h3>Sheet and signature inspector</h3>
      <div className="workbench-tools">
        <label>Signature <select aria-label="Signature" value={sig?.index ?? ''} onChange={e=>{setSignature(+e.target.value);setSheet(1);}}>
          {signatures.map(s=><option key={s.index} value={s.index}>{s.index}</option>)}</select></label>
        <label>Sheet <select aria-label="Sheet" value={sh?.index ?? ''} onChange={e=>setSheet(+e.target.value)}>
          {sig?.sheets.map(s=><option key={s.index} value={s.index}>{s.index}</option>)}</select></label>
        <button type="button" onClick={()=>setSide(side==='FRONT'?'BACK':'FRONT')}>Show {side==='FRONT'?'back':'front'}</button>
      </div>
      {sh && sd && <figure className="book-selected-sheet"><svg className="book-interactive-sheet" viewBox={`0 0 ${sh.widthMm} ${sh.heightMm}`} role="img" aria-label="Selected imposed sheet">
        {sd.slots.map(s=><g key={s.slotId}><rect x={s.xMm} y={s.yMm} width={s.widthMm} height={s.heightMm}
          fill={s.pageNumber===null?'#e1e5e1':s.pageNumber===selected?'#e9d9b9':'#fffefa'} stroke="#786c59" strokeWidth="1"/>
          <text x={s.xMm+s.widthMm/2} y={s.yMm+s.heightMm/2} textAnchor="middle" dominantBaseline="middle" fontSize={sh.widthMm/22}>
            {s.pageNumber===null?'Blank':`Page ${s.pageNumber}`}</text></g>)}
        <line x1={sh.widthMm / 2} x2={sh.widthMm / 2} y1="0" y2={sh.heightMm}
          stroke="#865b31" strokeDasharray="3 2" strokeWidth=".7" />
        {marks.map(mark => <circle key={mark.id} cx={mark.xMm} r={sh.widthMm / 190}
          cy={Number(mark.yBaseMm) + Number(mark.trimHeightMm) * mark.yOffsetNumerator / mark.yOffsetDenominator} fill="#9f4b30" />)}
      </svg><figcaption>Signature {sig?.index}, sheet {sh.index} · {side === 'FRONT' ? 'Front' : 'Back'} · {marks.length} binding marks</figcaption></figure>}
    </>}
    <p role="status">{message}</p>
  </section>;
}

