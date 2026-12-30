import type { BrickPart } from '../../api/brickClient';

export function BrickPartThumbnail({ part, color = 'red' }: { part: BrickPart; color?: string }) {
  const w = part.sizeX, d = part.sizeY, h = part.sizeZ;
  const scale = Math.min(70 / (w + d), 48 / ((w + d) * .48 + h * .9));
  const project = (x: number, y: number, z: number) => [60 + (x - y - (w - d) / 2) * scale,
    62 - (w + d) * scale * .24 + (x + y) * scale * .48 - z * scale * .9];
  const face = (points: number[][]) => points.map(([x, y, z]) => project(x, y, z).join(',')).join(' ');
  const palette = color === 'blue' ? ['#37659d', '#477cb9', '#91b7e4'] : ['#984b3e', '#bd6250', '#e99580'];
  return <svg viewBox="0 0 120 76" aria-hidden="true" className="brick-part-thumbnail">
    <polygon points={face([[0,d,0],[w,d,0],[w,d,h],[0,d,h]])} fill={palette[0]} stroke="#36473d" />
    <polygon points={face([[w,0,0],[w,d,0],[w,d,h],[w,0,h]])} fill={palette[1]} stroke="#36473d" />
    <polygon points={face([[0,0,h],[w,0,h],[w,d,h],[0,d,h]])} fill={palette[2]} stroke="#36473d" />
    {Array.from({ length: w * d }, (_, i) => {
      const [x,y] = project(i % w + .5, Math.floor(i / w) + .5, h);
      return <ellipse key={i} cx={x} cy={y} rx={scale * .28} ry={scale * .13} fill={palette[2]} stroke="#46574c" strokeWidth=".7" />;
    })}
  </svg>;
}
