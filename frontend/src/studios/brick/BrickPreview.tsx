import { memo, useId, useLayoutEffect, useMemo, useRef } from 'react';
import type { BrickCalculation, BrickPart } from '../../api/brickClient';
import { buildBrickScene, editedBrickScene, translatedBrickScene, type DraftPlacement } from './brickScene';

const BrickGlyph = memo(function BrickGlyph({ partCode, color, x, y, z, transform, shapeId }: {
  partCode: string; color: string; x: string; y: string; z: string;
  transform: string; shapeId: string;
}) {
  return <g stroke="#34423c" strokeWidth=".025" strokeLinejoin="round" transform={transform}>
    <title>{`${partCode} ${color} at ${x}, ${y}, ${z}`}</title>
    <use href={'#' + shapeId} />
  </g>;
});

type Scene = ReturnType<typeof buildBrickScene>;
const SceneGlyphs = memo(function SceneGlyphs({ scene, prefix }: { scene: Scene; prefix: string }) {
  return <>{scene.boxes.map(({ id, placement, shape, origin }) =>
    <BrickGlyph key={id} partCode={placement.partCode} color={placement.color}
      x={placement.x} y={placement.y} z={placement.z}
      transform={`translate(${origin[0]} ${origin[1]})`} shapeId={prefix + '-brick-' + shape} />)}</>;
});

/** Orthographic projection of the same integer-grid boxes sent to the calculator. */
export function BrickPreview({ placements, parts, bounds }: {
  placements: DraftPlacement[]; parts: BrickPart[]; bounds?: BrickCalculation['bounds'];
}) {
  const prefix = useId().replace(/[^a-zA-Z0-9_-]/g, '');
  const committed = useRef<{ placements: DraftPlacement[]; parts: BrickPart[]; bounds: typeof bounds; scene: Scene; translated: boolean } | null>(null);
  const glyphs = useRef<SVGGElement>(null);
  const render = useMemo(() => {
    const prior = committed.current;
    const move = prior && prior.parts === parts && !bounds && !prior.bounds
      ? translatedBrickScene(prior.placements, placements, prior.scene) : null;
    if (move) return { base: prior!.placements, scene: move.scene, offset: move.offset, viewBox: move.viewBox, translated: true };
    const edit = prior && prior.parts === parts && !bounds && !prior.bounds
      ? editedBrickScene(prior.placements, placements, prior.scene) : null;
    if (edit) return { base: placements, scene: edit, offset: [0, 0], viewBox: edit.viewBox, translated: false };
    const scene = buildBrickScene(placements, parts, bounds);
    return { base: placements, scene, offset: [0, 0], viewBox: scene.viewBox, translated: false };
  }, [placements, parts, bounds]);
  useLayoutEffect(() => {
    const wasTranslated = committed.current?.translated;
    // Keep native SVG titles accurate when geometry is moved as one group.
    if ((render.translated || wasTranslated) && glyphs.current) {
      const byId = new Map(placements.map(p => [p.placementId, p]));
      Array.from(glyphs.current.children).forEach((element, index) => {
        const p = byId.get(render.scene.boxes[index].id);
        const title = element.firstElementChild;
        const text = p && `${p.partCode} ${p.color} at ${p.x}, ${p.y}, ${p.z}`;
        if (text && title?.firstChild && title.firstChild.nodeValue !== text) title.firstChild.nodeValue = text;
      });
    }
    committed.current = { placements: render.base, parts, bounds, scene: render.scene, translated: render.translated };
  }, [render, placements, parts, bounds]);
  const scene = render.scene;
  const shapeId = (index: number) => prefix + '-brick-' + index;
  return <figure className="brick-preview">
    <figcaption><strong>3D placement preview</strong> <span>Isometric view · integer grid</span></figcaption>
    <svg role="img" aria-label={`Isometric preview of ${scene.boxes.length} placements`}
      viewBox={render.viewBox.join(' ')} preserveAspectRatio="xMidYMid meet">
      <defs>{scene.shapes.map((shape, index) => {
        const palette = shape.color === 'blue' ? ['#79a9e4','#4479bb','#305994'] : ['#e88e79','#c36150','#974438'];
        return <g key={shapeId(index)} id={shapeId(index)}>
          <polygon points={shape.faces[0]} fill={palette[2]} />
          <polygon points={shape.faces[1]} fill={palette[1]} />
          <polygon points={shape.faces[2]} fill={palette[0]} />
        </g>;
      })}</defs>
      <g ref={glyphs} transform={`translate(${render.offset[0]} ${render.offset[1]})`}>
        <SceneGlyphs scene={scene} prefix={prefix} />
      </g>
    </svg>
    <p>Preview shows occupied grid volumes. Connections and collisions are checked on calculation.</p>
  </figure>;
}
