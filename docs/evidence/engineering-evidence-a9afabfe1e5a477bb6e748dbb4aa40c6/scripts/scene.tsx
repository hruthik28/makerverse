import { useLayoutEffect } from 'react';
import { createRoot } from 'react-dom/client';
import { BrickPreview } from './src/studios/brick/BrickPreview';

const root = createRoot(document.getElementById('root')!);
const parts = [{ partCode: 'B-2X2', sizeX: 2, sizeY: 2, sizeZ: 1, colors: ['red'],
  rotations: [0, 90], connectionClass: 'test', description: 'synthetic' }];
type Placement = { placementId: string; partCode: string; color: string; x: string; y: string; z: string; rotationCode: string };
let placements: Placement[] = [];
function Scene({ items, done }: { items: Placement[]; done: () => void }) {
  useLayoutEffect(done);
  return <BrickPreview placements={items} parts={parts} />;
}
Object.assign(window, { renderScene: (count: number, step: number, mode: string) => {
  if (step === 0 || placements.length !== count) {
    placements = Array.from({ length: count }, (_, i) => ({ placementId: `p${i}`, partCode: 'B-2X2',
      color: 'red', x: String(i % 45 * 2), y: String(Math.floor(i / 45) * 2), z: '0', rotationCode: '0' }));
  } else {
    placements = placements.map((p, i) => mode === 'all' || i === 0
      ? { ...p, x: String(i % 45 * 2 + step % 2) } : p);
  }
  return new Promise<void>(resolve => root.render(<Scene items={placements} done={resolve} />));
} });
