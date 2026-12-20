import { describe, expect, it } from 'vitest';
import { buildBrickScene, translatedBrickScene } from '../src/studios/brick/brickScene';

const parts = [{ partCode: 'P', sizeX: 3, sizeY: 2, sizeZ: 1, colors: ['red'],
  rotations: [0, 90], connectionClass: 'test', description: 'test' }];
const placement = (id: string, x = '0', rotationCode = '0') => ({
  placementId: id, partCode: 'P', color: 'red', x, y: '0', z: '0', rotationCode,
});

describe('Brick scene geometry', () => {
  it('reuses geometry for a uniform translation and preserves the full projection bounds', () => {
    const initial = [placement('a', '-3'), placement('b', '4', '90')];
    const scene = buildBrickScene(initial, parts);
    const moved = initial.map(p => ({ ...p, x: String(Number(p.x) + 7), y: '2', z: '1' }));
    const translated = translatedBrickScene(initial, moved, scene);
    expect(translated?.scene).toBe(scene);
    expect(translated?.viewBox).toEqual(buildBrickScene(moved, parts).viewBox);
    expect(translated?.offset).toEqual([(7 - 2) * .866, (7 + 2) * .5 - 1]);
    expect(translatedBrickScene(initial, [moved[0], { ...moved[1], rotationCode: '0' }], scene)).toBeNull();
    expect(translatedBrickScene(initial, [moved[0], { ...moved[1], x: '99' }], scene)).toBeNull();
  });
  it('shares geometry for equal dimensions and respects rotation and painter order', () => {
    const scene = buildBrickScene([placement('b', '4'), placement('a'), placement('c', '8', '90')], parts);
    expect(scene.shapes).toHaveLength(2);
    expect(scene.boxes.map(b => b.id)).toEqual(['a', 'b', 'c']);
    expect(scene.boxes[0].shape).toBe(scene.boxes[1].shape);
    expect(scene.shapes[scene.boxes[2].shape].width).toBe(2);
    expect(scene.shapes[scene.boxes[2].shape].depth).toBe(3);
  });

  it('uses validated bounds when supplied and skips unknown or invalid placements', () => {
    const scene = buildBrickScene([placement('a'), placement('bad', '1.5'),
      { ...placement('missing'), partCode: 'unknown' }], parts,
      [{ placementId: 'a', bounds: { minX: -2, minY: 3, minZ: 4, maxX: 2, maxY: 5, maxZ: 6 } }]);
    expect(scene.boxes).toHaveLength(1);
    expect(scene.shapes[0]).toMatchObject({ width: 4, depth: 2, height: 2 });
    expect(scene.boxes[0].origin).toEqual([(-2 - 3) * .866, (-2 + 3) * .5 - 4]);
    expect(scene.viewBox.every(Number.isFinite)).toBe(true);
  });

  it('retains a finite empty view and deterministically orders equal depths', () => {
    expect(buildBrickScene([], parts).viewBox).toEqual([-.75, -.75, 2.5, 2.5]);
    const scene = buildBrickScene([placement('z'), placement('a')], parts);
    expect(scene.boxes.map(b => b.id)).toEqual(['a', 'z']);
  });
});

