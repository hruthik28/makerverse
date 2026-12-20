import { useLayoutEffect } from 'react';
import { createRoot } from 'react-dom/client';
import { BrickPreview } from './src/studios/brick/BrickPreview';

const root = createRoot(document.getElementById('root')!);
const parts = [{ partCode: 'B-2X2', sizeX: 2, sizeY: 2, sizeZ: 1, colors: ['red'], rotations: [0, 90], connectionClass: 'test', description: 'synthetic' }];
function Scene({ count, done, offset }: { count: number; done: () => void; offset: number }) {
  const placements = Array.from({ length: count }, (_, i) => ({ placementId: `p${i}`, partCode: 'B-2X2', color: 'red', x: String(i % 45 * 2 + offset), y: String(Math.floor(i / 45) * 2), z: '0', rotationCode: '0' }));
  useLayoutEffect(done);
  return <BrickPreview placements={placements} parts={parts} />;
}
Object.assign(window, { renderScene: (count: number, offset: number) => new Promise<void>(resolve => root.render(<Scene count={count} offset={offset} done={resolve} />)) });
