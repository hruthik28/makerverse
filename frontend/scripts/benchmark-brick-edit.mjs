import { chromium } from '@playwright/test';
import { createServer } from 'vite';
import { fileURLToPath } from 'node:url';
import { writeFile } from 'node:fs/promises';

const root = fileURLToPath(new URL('..', import.meta.url));
const server = await createServer({ root, server: { host: '127.0.0.1', port: 5199, strictPort: true } });
await server.listen();
let browser;
try {
  browser = await chromium.launch();
  const page = await browser.newPage();
  await page.goto('http://127.0.0.1:5199/');
  const results = await page.evaluate(async () => {
    const { buildBrickScene, editedBrickScene } = await import('/src/studios/brick/brickScene.ts');
    const parts = [{ partCode: 'unit', sizeX: 1, sizeY: 1, sizeZ: 1 }];
    return [10, 100, 500, 1000, 2000].map(count => {
      const initial = Array.from({ length: count }, (_, i) => ({
        placementId: String(i), partCode: 'unit', color: 'red', rotationCode: '0',
        x: String(i % 20), y: String(Math.floor(i / 20)), z: '0',
      }));
      const next = initial.map((p, i) => i === 0 ? { ...p, z: '1' } : p);
      const scene = buildBrickScene(initial, parts);
      const expected = buildBrickScene(next, parts);
      const edited = editedBrickScene(initial, next, scene);
      if (JSON.stringify(edited) !== JSON.stringify(expected)) throw new Error('Scene mismatch');
      function sample(fn) {
        for (let i = 0; i < 10; i++) fn();
        const times = [];
        for (let i = 0; i < 60; i++) {
          const start = performance.now();
          fn();
          times.push(performance.now() - start);
        }
        times.sort((a, b) => a - b);
        return { p50: times[29], p95: times[56] };
      }
      return { count, full: sample(() => buildBrickScene(next, parts)),
        edit: sample(() => editedBrickScene(initial, next, scene)) };
    });
  });
  const report = JSON.stringify({
    browser: browser.version(), unit: 'milliseconds', warmup: 10, samples: 60,
    scope: 'Scene computation for a single Z-coordinate edit. Excludes DOM and paint.',
    results,
  }, null, 2) + '\n';
  // Supply a new output path to retain a run. Existing evidence is never overwritten.
  if (process.argv[2]) await writeFile(process.argv[2], report, { flag: 'wx' });
  console.log(report);
} finally {
  await browser?.close();
  await server.close();
}
