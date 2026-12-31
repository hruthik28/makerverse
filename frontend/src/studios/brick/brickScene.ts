import type { BrickCalculation, BrickPart } from '../../api/brickClient';

export type DraftPlacement = { placementId: string; partCode: string; color: string;
  x: string; y: string; z: string; rotationCode: string };
type Point = [number, number];
type Shape = { width: number; depth: number; height: number; color: string;
  faces: string[]; extent: [number, number, number, number] };
type Box = { id: string; placement: DraftPlacement; shape: number; origin: Point; depth: number };
type Extent = [number, number, number, number];

const project = (x: number, y: number, z: number): Point => [(x-y)*.866, (x+y)*.5-z];
const faceIndices = [[1,2,6,5], [3,2,6,7], [4,5,6,7]];

function makeShape(width: number, depth: number, height: number, color: string): Shape {
  const points = [[0,0,0],[width,0,0],[width,depth,0],[0,depth,0],
    [0,0,height],[width,0,height],[width,depth,height],[0,depth,height]]
    .map(([x,y,z]) => project(x,y,z));
  const faces = faceIndices.map(indices => indices.map(i => points[i].join(',')).join(' '));
  let minX=Infinity, minY=Infinity, maxX=-Infinity, maxY=-Infinity;
  for (const [x,y] of points) {
    minX=Math.min(minX,x); minY=Math.min(minY,y); maxX=Math.max(maxX,x); maxY=Math.max(maxY,y);
  }
  return { width, depth, height, color, faces, extent:[minX,minY,maxX,maxY] };
}

/** Build one projection per distinct shape and use indexed catalogue and bounds lookups. */
export function buildBrickScene(placements: DraftPlacement[], parts: BrickPart[], bounds?: BrickCalculation['bounds']) {
  const partByCode = new Map<string, BrickPart>();
  for (const part of parts) if (!partByCode.has(part.partCode)) partByCode.set(part.partCode,part);
  const boundsById = new Map<string, NonNullable<BrickCalculation['bounds']>[number]['bounds']>();
  for (const item of bounds ?? []) if (!boundsById.has(item.placementId)) boundsById.set(item.placementId,item.bounds);
  const shapes: Shape[] = [], boxes: Box[] = [], shapeBySize = new Map<string,number>();
  let minX=Infinity, minY=Infinity, maxX=-Infinity, maxY=-Infinity;
  for (const placement of placements) {
    const part=partByCode.get(placement.partCode);
    const x=Number(placement.x), y=Number(placement.y), z=Number(placement.z);
    if (!part || ![x,y,z].every(Number.isSafeInteger)) continue;
    const swap=placement.rotationCode === '90' || placement.rotationCode === '270';
    const bound=boundsById.get(placement.placementId);
    const x0=bound?.minX ?? x, y0=bound?.minY ?? y, z0=bound?.minZ ?? z;
    const width=bound ? bound.maxX-x0 : swap ? part.sizeY : part.sizeX;
    const depth=bound ? bound.maxY-y0 : swap ? part.sizeX : part.sizeY;
    const height=bound ? bound.maxZ-z0 : part.sizeZ;
    const color=placement.color === 'blue' ? 'blue' : 'red';
    const key=[width,depth,height,color].join('/');
    let shape=shapeBySize.get(key);
    if (shape === undefined) {
      shape=shapes.length; shapeBySize.set(key,shape); shapes.push(makeShape(width,depth,height,color));
    }
    const origin=project(x0,y0,z0), extent=shapes[shape].extent;
    minX=Math.min(minX,origin[0]+extent[0]); minY=Math.min(minY,origin[1]+extent[1]);
    maxX=Math.max(maxX,origin[0]+extent[2]); maxY=Math.max(maxY,origin[1]+extent[3]);
    boxes.push({ id:placement.placementId, placement, shape, origin, depth:x0+y0+z0 });
  }
  boxes.sort((a,b) => a.depth-b.depth || a.id.localeCompare(b.id));
  const extent: Extent = [minX,minY,maxX,maxY];
  return { shapes, boxes, extent, viewBox: sceneViewBox(extent, [0,0]) };
}

function sceneViewBox([left, top, right, bottom]: Extent, [dx, dy]: Point) {
  const minX=Math.min(0,left+dx), minY=Math.min(0,top+dy);
  const maxX=Math.max(1,right+dx), maxY=Math.max(1,bottom+dy);
  return [minX-.75,minY-.75,maxX-minX+1.5,maxY-minY+1.5] as const;
}

/** Reuse the painter order and projected geometry when every placement moves together. */
export function translatedBrickScene(previous: DraftPlacement[], next: DraftPlacement[],
  scene: ReturnType<typeof buildBrickScene>) {
  if (!previous.length || previous.length !== next.length || scene.boxes.length !== previous.length) return null;
  const delta = (axis: 'x' | 'y' | 'z') => Number(next[0][axis])-Number(previous[0][axis]);
  const dx=delta('x'), dy=delta('y'), dz=delta('z');
  if (![dx,dy,dz].every(Number.isSafeInteger)) return null;
  for (let i=0;i<previous.length;i++) {
    const a=previous[i], b=next[i];
    if (a.placementId!==b.placementId || a.partCode!==b.partCode || a.color!==b.color ||
        a.rotationCode!==b.rotationCode || ![a.x,a.y,a.z,b.x,b.y,b.z].every(v=>Number.isSafeInteger(Number(v))) ||
        Number(b.x)-Number(a.x)!==dx || Number(b.y)-Number(a.y)!==dy || Number(b.z)-Number(a.z)!==dz) return null;
  }
  const offset=project(dx,dy,dz);
  return { scene, offset, viewBox:sceneViewBox(scene.extent,offset) };
}

/** Update one coordinate edit without rebuilding the other projected boxes. */
export function editedBrickScene(previous: DraftPlacement[], next: DraftPlacement[],
  scene: ReturnType<typeof buildBrickScene>) {
  if (previous.length !== next.length || scene.boxes.length !== previous.length) return null;
  let changed = -1;
  for (let i = 0; i < previous.length; i++) {
    const a = previous[i], b = next[i];
    if (a.placementId !== b.placementId || a.partCode !== b.partCode ||
        a.color !== b.color || a.rotationCode !== b.rotationCode) return null;
    if (a.x !== b.x || a.y !== b.y || a.z !== b.z) {
        if (Number(a.x !== b.x) + Number(a.y !== b.y) + Number(a.z !== b.z) !== 1) return null;
      if (changed !== -1 || ![b.x, b.y, b.z].every(v => Number.isSafeInteger(Number(v)))) return null;
      changed = i;
    }
  }
  if (changed < 0) return null;
  const placement = next[changed];
  const index = scene.boxes.findIndex(box => box.id === placement.placementId);
  if (index < 0) return null;
  const x = Number(placement.x), y = Number(placement.y), z = Number(placement.z);
  const box = { ...scene.boxes[index], placement, origin: project(x, y, z), depth: x + y + z };
    const placementsById = new Map(next.map(item => [item.placementId, item]));
    const boxes = scene.boxes.map(item => ({ ...item, placement: placementsById.get(item.id) ?? item.placement }));
  boxes.splice(index, 1);
  const compare = (a: Box, b: Box) => a.depth - b.depth || a.id.localeCompare(b.id);
  let low = 0, high = boxes.length;
  while (low < high) {
    const mid = (low + high) >>> 1;
    if (compare(boxes[mid], box) < 0) low = mid + 1;
    else high = mid;
  }
  boxes.splice(low, 0, box);
  let left = Infinity, top = Infinity, right = -Infinity, bottom = -Infinity;
  for (const item of boxes) {
    const [a, b, c, d] = scene.shapes[item.shape].extent;
    left = Math.min(left, item.origin[0] + a);
    top = Math.min(top, item.origin[1] + b);
    right = Math.max(right, item.origin[0] + c);
    bottom = Math.max(bottom, item.origin[1] + d);
  }
  const extent: Extent = [left, top, right, bottom];
  return { shapes: scene.shapes, boxes, extent, viewBox: sceneViewBox(extent, [0, 0]) };
}
