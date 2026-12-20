import type { Page } from '@playwright/test';
import { writeFile } from 'node:fs/promises';
import { createHash } from 'node:crypto';

// Store runtime metadata beside each full-page image. URLs can contain account
// tokens, so the caller supplies a non-sensitive state name instead.
export async function captureVisual(page: Page, name: string, directory: 'visual' | 'visual-matrix' = 'visual') {
  if (!/^[a-z0-9-]+$/.test(name)) throw new Error('Invalid visual state name');
  const viewport = page.viewportSize();
  const browser = page.context().browser();
  if (!viewport || !browser) throw new Error('Visual capture requires a browser viewport');
  const base = `test-results/${directory}/${name}`;
  const image = await page.screenshot({ path: `${base}.png`, fullPage: true });
  await writeFile(`${base}.json`, JSON.stringify({
    schemaVersion: 1, name, viewport, browserVersion: browser.version(),
    capturedAt: new Date().toISOString(), fullPage: true, sha256: createHash('sha256').update(image).digest('hex'),
  }) + '\n');
}
