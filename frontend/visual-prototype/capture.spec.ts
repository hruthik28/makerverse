import { expect, test } from '@playwright/test';
import { createHash } from 'node:crypto';
import { execFileSync } from 'node:child_process';
import { mkdir, readFile, readdir, writeFile } from 'node:fs/promises';
import path from 'node:path';

const states = [
  { id: 'dashboard-desktop', route: '/', width: 1440, height: 960 },
  { id: 'dashboard-narrow', route: '/', width: 390, height: 844 },
  { id: 'paper-shell', route: '/#/workspace/p1/paper', width: 1440, height: 960 },
  { id: 'book-shell', route: '/#/workspace/p2/book', width: 1440, height: 960 },
  { id: 'brick-shell', route: '/#/workspace/p3/brick', width: 1440, height: 960 },
] as const;

const sha = (bytes: Buffer | string) => createHash('sha256').update(bytes).digest('hex');

async function sourceIdentity() {
  const files: string[] = [];
  async function visit(folder: string) {
    for (const entry of await readdir(folder, { withFileTypes: true })) {
      const name = path.join(folder, entry.name);
      if (entry.isDirectory()) await visit(name);
      else if (entry.isFile()) files.push(name);
    }
  }
  await visit('src');
  const hash = createHash('sha256');
  for (const name of files.sort()) {
    hash.update(name.split(path.sep).join('/') + '\0');
    hash.update(sha(await readFile(name)));
  }
  return hash.digest('hex');
}

test('capture or compare synthetic prototype states', async ({ page, browser }) => {
  test.skip(!process.env.MAKERVERSE_VISUAL_MODE, 'Opt-in visual capture only');
  const mode = process.env.MAKERVERSE_VISUAL_MODE;
  if (mode !== 'capture' && mode !== 'compare') throw new Error('Use capture or compare mode');
  const directory = mode === 'capture' ? 'test-results/go-visual-baseline' : 'test-results/go-visual-comparison';
  await mkdir('test-results', { recursive: true });
  // Never overwrite an earlier capture or baseline.
  await mkdir(directory);
  await page.route('**/api/v1/health', route => route.fulfill({
    status: 503, contentType: 'application/problem+json', body: '{"code":"SERVICE_UNAVAILABLE"}',
  }));
  const identity = {
    commit: execFileSync('git', ['rev-parse', 'HEAD'], { encoding: 'utf8' }).trim(),
    frontendSourceSha256: await sourceIdentity(),
    browser: browser.version(),
  };
  const entries = [];
  for (const state of states) {
    await page.setViewportSize({ width: state.width, height: state.height });
    await page.goto(state.route);
    await expect(page.getByRole('main')).toBeVisible();
    await page.evaluate(() => document.fonts.ready);
    const bytes = await page.screenshot({ fullPage: true, animations: 'disabled' });
    await writeFile(path.join(directory, state.id + '.png'), bytes, { flag: 'wx' });
    entries.push({ ...state, sha256: sha(bytes) });
  }
  let comparison: { id: string; identical: boolean }[] | null = null;
  if (mode === 'compare') {
    const baseline = JSON.parse(await readFile('test-results/go-visual-baseline/manifest.json', 'utf8'));
    if (baseline.identity.browser !== identity.browser || !Array.isArray(baseline.entries)
      || baseline.entries.length !== entries.length) throw new Error('Incompatible visual baseline');
    comparison = [];
    for (const entry of entries) {
      const original = baseline.entries.find((item: typeof entry) => item.id === entry.id);
      if (!original || original.route !== entry.route || original.width !== entry.width
        || original.height !== entry.height) throw new Error('Baseline state mismatch');
      const originalBytes = await readFile(path.join('test-results/go-visual-baseline', entry.id + '.png'));
      if (sha(originalBytes) !== original.sha256) throw new Error('Baseline hash mismatch');
      comparison.push({ id: entry.id, identical: entry.sha256 === original.sha256 });
    }
  }
  await writeFile(path.join(directory, 'manifest.json'),
    JSON.stringify({ schemaVersion: 1, scope: 'synthetic-prototype', identity, entries, comparison,
      ownerDisposition: 'PENDING' }, null, 2) + '\n', { flag: 'wx' });
});
