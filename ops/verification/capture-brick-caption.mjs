import { createRequire } from 'node:module';
import { spawn } from 'node:child_process';
import { createHash } from 'node:crypto';
import { mkdir, readFile, writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';

const frontend = resolve('frontend');
const require = createRequire(resolve(frontend, 'package.json'));
const { chromium } = require('@playwright/test');
const output = resolve(process.argv[2]);
await mkdir(output, { recursive: false });
const server = spawn(process.execPath, [resolve(frontend, 'node_modules/vite/bin/vite.js'),
  '--host', '127.0.0.1', '--port', '5199', '--strictPort'], { cwd: frontend, stdio: 'ignore' });
let browser;
try {
  let ready = false;
  for (let attempt = 0; attempt < 100; attempt++) {
    try { if ((await fetch('http://127.0.0.1:5199')).ok) { ready = true; break; } } catch {}
    if (server.exitCode !== null) break;
    await new Promise(resolve => setTimeout(resolve, 200));
  }
  if (!ready) throw new Error('Local visual evidence server did not start');
  browser = await chromium.launch();
  const captures = [];
  for (const viewport of [{width: 390, height: 844}, {width: 900, height: 900}, {width: 1440, height: 960}]) {
    const page = await browser.newPage({ viewport });
    await page.goto('http://127.0.0.1:5199/#/workspace/p3/brick');
    const label = await page.locator('.brick-scene-label').boundingBox();
    const controls = await page.locator('.canvas-controls').boundingBox();
    if (!label || !controls || label.y + label.height > controls.y) throw new Error('Caption overlaps controls');
    const file = `brick-caption-${viewport.width}.png`;
    await page.screenshot({ path: resolve(output, file), fullPage: true });
    const bytes = await readFile(resolve(output, file));
    captures.push({ file, viewport, bytes: bytes.length, sha256: createHash('sha256').update(bytes).digest('hex') });
    await page.close();
  }
  await writeFile(resolve(output, 'captures.json'), JSON.stringify({
    observedAt: new Date().toISOString(), browser: browser.version(),
    route: '/#/workspace/p3/brick', scope: 'Prototype caption only', captures
  }, null, 2));
} finally {
  if (browser) await browser.close();
  server.kill();
}
