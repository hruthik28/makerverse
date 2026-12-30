import type { PaperConfig, PaperDesign } from '../../api/paperClient';

/** Local editor experiment. Coordinates are integer micrometres from the sheet's top left. */
export type CanvasSheet = { width: number; height: number; top: number; right: number; bottom: number; left: number };
export type CanvasItem = { id: string; config: PaperConfig; centerX: number; centerY: number; quarterTurns: number;
  foldStage: number; foldDirection: 'MOUNTAIN' | 'VALLEY' };
export type CanvasDraft = { sheet: CanvasSheet; items: CanvasItem[] };
type Point = { x: number; y: number };
export type CanvasFinding = { id: string; code: 'OUTSIDE_PRINTABLE_AREA' | 'OBJECT_OVERLAP'; otherId?: string };

export function projectCanvasPoint(item: CanvasItem, design: PaperDesign, point: Point): Point {
  const b=design.net.cutBounds, x=point.x-(b.minX+b.maxX)/2, y=point.y-(b.minY+b.maxY)/2;
  const turns=((item.quarterTurns%4)+4)%4;
  const [u,v]=[[x,y],[-y,x],[-x,-y],[y,-x]][turns];
  return { x: item.centerX/1000+u, y: item.centerY/1000+v };
}

// Generated faces and tabs are convex. Touching edges have no occupied area in common.
function overlaps(a: Point[], b: Point[]) {
  for (const polygon of [a,b]) for (let i=0;i<polygon.length;i++) {
    const p=polygon[i], q=polygon[(i+1)%polygon.length], nx=-(q.y-p.y), ny=q.x-p.x;
    const pa=a.map(v=>v.x*nx+v.y*ny), pb=b.map(v=>v.x*nx+v.y*ny);
    if (Math.max(...pa)<=Math.min(...pb)+1e-8 || Math.max(...pb)<=Math.min(...pa)+1e-8) return false;
  }
  return true;
}

/** Designs must come from the matching validated model. This preview is never authoritative. */
export function assessCanvasDraft(draft: CanvasDraft, designs: ReadonlyMap<string, PaperDesign>): CanvasFinding[] {
  const s=draft.sheet;
  if (![s.width,s.height,s.top,s.right,s.bottom,s.left].every(Number.isSafeInteger)
    || s.width<=0 || s.height<=0 || s.width>2000000 || s.height>2000000
    || Math.min(s.top,s.right,s.bottom,s.left)<0 || s.left+s.right>=s.width || s.top+s.bottom>=s.height
    || !draft.items.length || draft.items.length>100 || new Set(draft.items.map(i=>i.id)).size!==draft.items.length)
    throw new Error('Invalid canvas draft');
  const findings: CanvasFinding[]=[], occupied: Array<{id:string;polygons:Point[][]}>=[];
  for (const item of draft.items) {
    const design=designs.get(item.id);
    if (!design || ![item.centerX,item.centerY,item.quarterTurns,item.foldStage].every(Number.isSafeInteger)
      || item.quarterTurns<0 || item.quarterTurns>3 || item.foldStage<0 || item.foldStage>design.instructions.length
      || !['MOUNTAIN','VALLEY'].includes(item.foldDirection)) throw new Error('Invalid canvas object');
    const polygons=[...design.net.faces,...design.net.tabs].map(p=>p.points.map(v=>projectCanvasPoint(item,design,v)));
    if (polygons.flat().some(p=>p.x<s.left/1000-1e-8 || p.x>(s.width-s.right)/1000+1e-8
      || p.y<s.top/1000-1e-8 || p.y>(s.height-s.bottom)/1000+1e-8)) findings.push({id:item.id,code:'OUTSIDE_PRINTABLE_AREA'});
    for (const previous of occupied) if (polygons.some(a=>previous.polygons.some(b=>overlaps(a,b))))
      findings.push({id:item.id,code:'OBJECT_OVERLAP',otherId:previous.id});
    occupied.push({id:item.id,polygons});
  }
  return findings;
}

export function editCanvasItems(draft: CanvasDraft, ids: ReadonlySet<string>, edit: (item: CanvasItem) => CanvasItem): CanvasDraft {
  return { ...draft, items: draft.items.map(item=>ids.has(item.id)?edit(item):item) };
}

export function duplicateCanvasItems(draft: CanvasDraft, ids: ReadonlySet<string>, newId: () => string, dx: number, dy: number): CanvasDraft {
  const copies=draft.items.filter(item=>ids.has(item.id)).map(item=>({...item,id:newId(),centerX:item.centerX+dx,centerY:item.centerY+dy}));
  return { ...draft, items:[...draft.items,...copies] };
}

export function removeCanvasItems(draft: CanvasDraft, ids: ReadonlySet<string>): CanvasDraft {
  return { ...draft, items:draft.items.filter(item=>!ids.has(item.id)) };
}
