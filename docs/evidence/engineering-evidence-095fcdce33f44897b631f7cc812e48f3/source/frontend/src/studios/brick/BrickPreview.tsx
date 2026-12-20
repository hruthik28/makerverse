import { memo, useId, useMemo } from 'react';
import type { BrickCalculation, BrickPart } from '../../api/brickClient';
import { buildBrickScene, type DraftPlacement } from './brickScene';

const BrickGlyph = memo(function BrickGlyph({ partCode, color, x, y, z, transform, shapeId }: {
  partCode: string; color: string; x: string; y: string; z: string;
  transform: string; shapeId: string;
}) {
  return <g stroke="#34423c" strokeWidth=".025" strokeLinejoin="round" transform={transform}>
    <title>{partCode} {color} at {x}, {y}, {z}</title>
    <use href={'#' + shapeId} />
  </g>;
});

/** Orthographic projection of the same integer-grid boxes sent to the calculator. */
export function BrickPreview({ placements, parts, bounds }: {
  placements: DraftPlacement[]; parts: BrickPart[]; bounds?: BrickCalculation['bounds'];
}) {
  const prefix = useId().replace(/[^a-zA-Z0-9_-]/g, '');
  const scene = useMemo(() => buildBrickScene(placements, parts, bounds), [placements, parts, bounds]);
  const shapeId = (index: number) => prefix + '-brick-' + index;
  return <figure className="brick-preview">
    <figcaption><strong>3D placement preview</strong> <span>Isometric view · integer grid</span></figcaption>
    <svg role="img" aria-label={`Isometric preview of ${scene.boxes.length} placements`}
      viewBox={scene.viewBox.join(' ')} preserveAspectRatio="xMidYMid meet">
      <defs>{scene.shapes.map((shape, index) => {
        const palette = shape.color === 'blue' ? ['#79a9e4','#4479bb','#305994'] : ['#e88e79','#c36150','#974438'];
        return <g key={shapeId(index)} id={shapeId(index)}>
          <polygon points={shape.faces[0]} fill={palette[2]} />
          <polygon points={shape.faces[1]} fill={palette[1]} />
          <polygon points={shape.faces[2]} fill={palette[0]} />
        </g>;
      })}</defs>
      {scene.boxes.map(({ id, placement, shape, origin }) =>
        <BrickGlyph key={id} partCode={placement.partCode} color={placement.color}
          x={placement.x} y={placement.y} z={placement.z}
          transform={`translate(${origin[0]} ${origin[1]})`} shapeId={shapeId(shape)} />)}
    </svg>
    <p>Preview shows occupied grid volumes. Connections and collisions are checked on calculation.</p>
  </figure>;
}
