import type { PaperDesign } from '../../api/paperClient';

type V = [number, number, number];
const sub = (a: V, b: V): V => [a[0]-b[0], a[1]-b[1], a[2]-b[2]];
const dot = (a: V, b: V) => a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
const cross = (a: V, b: V): V => [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]];
const norm = (a: V): V => { const n = Math.hypot(...a); return a.map(x => x/n) as V; };
const mean = (p: V[]): V => [0,1,2].map(i => p.reduce((s,v) => s+v[i],0)/p.length) as V;
const distance = (a: V,b: V) => Math.hypot(...sub(a,b));
const edges = (p: V[]) => p.map((v,i) => distance(v,p[(i+1)%p.length])).sort((a,b) => a-b);
function sameShape(a: V[], b: V[]) {
  const x=edges(a), y=edges(b);
  return x.length===y.length && x.every((n,i) => Math.abs(n-y[i])<1e-5*Math.max(1,n));
}
function rotate(p: V, a: V, b: V, angle: number): V {
  const u=norm(sub(b,a)), v=sub(p,a), c=Math.cos(angle), s=Math.sin(angle), w=cross(u,v), d=dot(u,v);
  return [0,1,2].map(i => a[i]+v[i]*c+w[i]*s+u[i]*d*(1-c)) as V;
}

/** Fold the generated face tree around its shared edges using the solid's dihedral angles. */
export function foldedFaces(design: PaperDesign, completed: number, fraction: number, valley: boolean) {
  const net=design.net.faces.map(f => ({id:f.id, points:f.points.map(p => [p.x,p.y,0] as V)}));
  const vertices=new Map(design.solid.vertices.map(v => [v.id,[v.x,v.y,v.z] as V]));
  const center=mean([...vertices.values()]);
  const solid=design.solid.faces.map(f => {
    const points=f.vertexIds.map(id => vertices.get(id)!);
    let normal=norm(cross(sub(points[1],points[0]),sub(points[2],points[0])));
    if (dot(normal,sub(mean(points),center))<0) normal=normal.map(n => -n) as V;
    return {ids:f.vertexIds, points, normal};
  });
  const byId=new Map(net.map(f => [f.id,f]));
  const assigned=new Map<string, (typeof solid)[number]>();
  const used=new Set<(typeof solid)[number]>();
  function hingeLength(id: string, edgeId: string) {
    const face=byId.get(id)!;
    const names=face.points.length===4?['S','E','N','W']:['A','B','C'];
    const i=names.indexOf(edgeId);
    return i<0 ? NaN : distance(face.points[i],face.points[(i+1)%face.points.length]);
  }
  function match(index: number): boolean {
    if (index===net.length) return true;
    const face=net[index];
    for (const candidate of solid) {
      if (used.has(candidate) || !sameShape(face.points,candidate.points)) continue;
      const compatible=design.net.folds.every(fold=>{
        const other=fold.faceA===face.id?fold.faceB:fold.faceB===face.id?fold.faceA:null;
        const paired=other?assigned.get(other):undefined;
        if (!paired) return true;
        const shared=candidate.ids.filter(id=>paired.ids.includes(id));
        const length=hingeLength(fold.faceA,fold.edgeA);
        return shared.length===2 && Math.abs(distance(vertices.get(shared[0])!,vertices.get(shared[1])!)-length)<1e-5*Math.max(1,length);
      });
      if (!compatible) continue;
      assigned.set(face.id,candidate); used.add(candidate);
      if (match(index+1)) return true;
      assigned.delete(face.id); used.delete(candidate);
    }
    return false;
  }
  if (!match(0)) throw new Error('The generated net could not be matched to the solid.');
  type Hinge = {a:V; b:V; angle:number; index:number};
  const paths=new Map<string,Hinge[]>([[net[0].id,[]]]);
  for (let pass=0;pass<net.length;pass++) design.net.folds.forEach((fold,index) => {
    const a=byId.get(fold.faceA)!, b=byId.get(fold.faceB)!;
    const parent=paths.has(a.id)?a:paths.has(b.id)?b:null;
    if (!parent) return;
    const child=parent===a?b:a;
    if (paths.has(child.id)) return;
    const names=parent.points.length===4?['S','E','N','W']:['A','B','C'];
    const edge=names.indexOf(parent===a?fold.edgeA:fold.edgeB);
    if (edge<0) return;
    const start=parent.points[edge], end=parent.points[(edge+1)%parent.points.length];
    const first=assigned.get(parent.id)!, second=assigned.get(child.id)!;
    const angle=Math.acos(Math.max(-1,Math.min(1,dot(first.normal,second.normal))));
    const sign=Math.sign(cross(sub(end,start),sub(mean(child.points),start))[2]) || 1;
    paths.set(child.id,[...paths.get(parent.id)!,{a:start,b:end,angle:angle*sign,index:index+1}]);
  });
  return net.map(face => ({id:face.id, points:face.points.map(p => {
    let q=p;
    for (const hinge of [...(paths.get(face.id)??[])].reverse()) {
      const amount=hinge.index<=completed?1:hinge.index===completed+1?fraction:0;
      q=rotate(q,hinge.a,hinge.b,hinge.angle*amount*(valley?-1:1));
    }
    return q;
  })}));
}
