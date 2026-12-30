import type { PaperDesign } from '../../api/paperClient';

export function SolidView({ design, angle, tilt }: { design: PaperDesign; angle: number; tilt: number }) {
  const a = angle*Math.PI/180, t = tilt*Math.PI/180;
  const vertices = design.solid.vertices;
  const center = ['x','y','z'].map(k => vertices.reduce((s,v)=>s+v[k as 'x'|'y'|'z'],0)/vertices.length);
  const points = new Map(vertices.map(v => {
    const x=v.x-center[0], y=v.y-center[1], z=v.z-center[2];
    const u=x*Math.cos(a)-y*Math.sin(a), w=x*Math.sin(a)+y*Math.cos(a);
    return [v.id, [u, w*Math.sin(t)-z*Math.cos(t), w*Math.cos(t)+z*Math.sin(t)]];
  }));
  const extent = Math.max(1, ...[...points.values()].flatMap(p=>[Math.abs(p[0]),Math.abs(p[1])]))*1.2;
  const faces = design.solid.faces.map(f=>({ id:f.id, points:f.vertexIds.map(id=>points.get(id)!).filter(Boolean) }))
    .sort((l,r)=>l.points.reduce((s,p)=>s+p[2],0)/l.points.length-r.points.reduce((s,p)=>s+p[2],0)/r.points.length);
  return <svg className="paper-board paper-board--solid" role="img" aria-label="Rotatable folded solid" viewBox={`${-extent} ${-extent} ${extent*2} ${extent*2}`}>
    <g>{faces.map(face => {
      const [p, q, r] = face.points;
      const [ux, uy, uz] = q.map((value, index) => value - p[index]);
      const [vx, vy, vz] = r.map((value, index) => value - p[index]);
      const normal = [uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx];
      const outward = normal.reduce((dot, value, index) => dot + value * p[index], 0) < 0 ? -1 : 1;
      const light = outward * (-.35 * normal[0] - .48 * normal[1] + .7 * normal[2]) / Math.hypot(...normal);
      const tone = Math.max(66, Math.min(96, 81 + light * 16));
      return <polygon key={face.id} points={face.points.map(point => point.slice(0, 2).join(',')).join(' ')}
        fill={`hsl(41 30% ${tone}%)`} stroke="#766950" strokeWidth={extent / 180} strokeLinejoin="round" />;
    })}</g>
  </svg>;
}
