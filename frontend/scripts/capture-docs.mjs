import { chromium } from '@playwright/test';
import { createServer } from 'vite';
import { mkdir } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('..', import.meta.url));
const output = fileURLToPath(new URL('../../docs/screens/', import.meta.url));
await mkdir(output, { recursive: true });
const server = await createServer({ root, server: { host: '127.0.0.1', port: 5197, strictPort: true } });
await server.listen();
let browser;
try {
  browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 1 });
  const base = 'http://127.0.0.1:5197/';
  await page.goto(base);
  await page.getByRole('heading', { name: 'Your projects' }).waitFor();
  if (await page.title() !== 'Your projects | MAKERVERSE') throw new Error('Project room title is incorrect.');
  await page.screenshot({ path: `${output}/projects.png` });
  for (const [name, project] of [['paper', 'Folded study / cube'], ['book', 'Field notes, A5'], ['brick', 'Garden kiosk']]) {
    await page.goto(base);
    await page.getByRole('link', { name: project }).click();
    await page.getByText('Sample illustration', { exact: true }).waitFor();
    if (await page.title() !== `${project} | MAKERVERSE`) throw new Error(`Incorrect title for ${project}.`);
    await page.screenshot({ path: `${output}/${name}-prototype.png` });
  }
  await page.goto(`${base}#/workspace/p1/paper`);
  await page.getByRole('button', { name: 'Model', exact: true }).click();
  await page.getByRole('img', { name: /static isometric illustration/i }).waitFor();
  await page.screenshot({ path: `${output}/paper-model-prototype.png` });
  await page.getByRole('link', { name: 'Design review' }).click();
  await page.getByText('Example findings · not calculated').waitFor();
  await page.getByRole('link', { name: /Export preview/ }).click();
  await page.getByText('Nothing will be downloaded').waitFor();
  await page.goto(`${base}#/new`);
  await page.getByRole('textbox', { name: 'Project name' }).fill('Documentation example');
  await page.getByRole('button', { name: 'Create project' }).click();
  await page.getByRole('heading', { name: 'Documentation example' }).waitFor();
  await page.reload();
  await page.goto(base);
  await page.getByRole('heading', { name: 'Your projects' }).waitFor();
  if (await page.getByRole('link', { name: 'Documentation example' }).count()) {
    throw new Error('Prototype project unexpectedly survived reload.');
  }
  console.log('Checked dashboard, three prototype workspaces, Paper view and review, export preview, and session-only creation.');
} finally {
  await browser?.close();
  await server.close();
}
