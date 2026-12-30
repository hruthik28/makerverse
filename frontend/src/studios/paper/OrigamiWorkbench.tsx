import { useState } from 'react';

type Point = readonly [number, number];
const corners: readonly Point[] = [[-1, -1], [1, -1], [1, 1], [-1, 1]];
const edges: readonly Point[] = [[0, -1], [1, 0], [0, 1], [-1, 0]];
const directions = ['top-left', 'top-right', 'bottom-right', 'bottom-left'];

function project([x, y]: Point, height: number, overhead: boolean): Point {
  return overhead ? [180 + x * 100, 137 + y * 100] : [180 + (x - y * .28) * 100, 151 + y * 69 - height * 88];
}

function coordinates(points: readonly Point[]) {
  return points.map(([x, y]) => `${x.toFixed(2)},${y.toFixed(2)}`).join(' ');
}

/** Four corner-to-centre folds of a square. Preview geometry stays in this guide. */
export function OrigamiWorkbench() {
  const [progress, setProgress] = useState(0);
  const [overhead, setOverhead] = useState(false);
  const completed = Math.floor(progress);
  const describe = completed === 4 ? 'All four corners meet at the centre.'
    : `Bring the ${directions[completed]} corner to the centre along its dashed crease.`;
  const sheet = edges.map(edge => project(edge, 0, overhead));
  const flaps = corners.map(([x, y], index) => {
    const angle = Math.PI * Math.max(0, Math.min(1, progress - index));
    const position = (1 + Math.cos(angle)) / 2;
    const height = Math.sin(angle) / Math.SQRT2;
    const previous = sheet[(index + 3) % 4];
    const next = sheet[index];
    return { index, height, previous, next, tip: project([x * position, y * position], height, overhead),
      turned: angle > Math.PI / 2 };
  }).sort((a, b) => a.height - b.height);

  return <section className="origami-guide" aria-labelledby="origami-title">
    <div className="studio-stage-title"><h2 id="origami-title">Origami envelope</h2><p>Four corner folds on a square sheet.</p></div>
    <svg className="paper-board origami-board" viewBox="0 0 360 275" role="img" aria-label="Square sheet and moving origami flaps">
      <polygon points={coordinates(sheet)} fill="#f3d8a8" stroke="#725b39" />
      {flaps.map(({ index, previous, next, tip, turned }) => <g key={index}>
        <polygon points={coordinates([previous, next, tip])} fill={turned ? '#e2b77c' : '#fff1d1'} stroke="#725b39" strokeLinejoin="round" />
        <line x1={previous[0]} y1={previous[1]} x2={next[0]} y2={next[1]}
          stroke="#845527" strokeWidth={index === completed ? 2 : 1} strokeDasharray="5 4" />
      </g>)}
      <circle cx={project([0, 0], 0, overhead)[0]} cy={project([0, 0], 0, overhead)[1]} r="2.5" fill="#74552d" />
    </svg>
    <div className="paper-tools origami-controls">
      <button type="button" disabled={progress <= 0} onClick={() => setProgress(Math.max(0, Math.ceil(progress) - 1))}>Previous crease</button>
      <button type="button" disabled={progress >= 4} onClick={() => setProgress(Math.min(4, completed + 1))}>Next crease</button>
      <button type="button" aria-pressed={overhead} onClick={() => setOverhead(value => !value)}>Overhead view</button>
      <label>Fold progress <input type="range" aria-valuetext={`${completed} of 4 folds complete`} min="0" max="4" step="0.05"
        value={progress} onChange={event => setProgress(event.target.valueAsNumber)} /></label>
    </div>
    <p className="studio-stage-status" role="status">{describe}</p>
  </section>;
}
