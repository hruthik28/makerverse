import { chromium } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';
import { createServer } from 'vite';
import { readFile } from 'node:fs/promises';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('..', import.meta.url));
const screens = fileURLToPath(new URL('../../docs/screens/', import.meta.url));
const server = await createServer({ root, server: { host: '127.0.0.1', port: 5198, strictPort: true } });
await server.listen();
let browser;
try {
  browser = await chromium.launch();
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  const page = await context.newPage();
  await page.goto('http://127.0.0.1:5198/landing.html');
  await page.getByRole('heading', { name: 'Plan a craft in the browser' }).waitFor();
  await page.getByRole('img', { name: /sample Paper workspace/i }).waitFor();
  const accessibility = await new AxeBuilder({ page }).analyze();
  if (accessibility.violations.length) {
    throw new Error(`Landing accessibility violations: ${accessibility.violations.map((item) => item.id).join(', ')}`);
  }
  if (!(await page.locator('.hero-image img').evaluate((img) => img.complete && img.naturalWidth > 0))) {
    throw new Error('The Paper screenshot did not load.');
  }
  await page.screenshot({ path: `${screens}/landing-desktop.png`, fullPage: true });
  await page.keyboard.press('Tab');
  if (!(await page.getByRole('link', { name: 'Skip to content' }).evaluate((el) => el === document.activeElement))) {
    throw new Error('Skip link is not the first keyboard target.');
  }
  await page.setViewportSize({ width: 375, height: 800 });
  const mobileAccessibility = await new AxeBuilder({ page }).analyze();
  if (mobileAccessibility.violations.length) {
    throw new Error(`Mobile accessibility violations: ${mobileAccessibility.violations.map((item) => item.id).join(', ')}`);
  }
  if (!(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth))) {
    throw new Error('Landing page has horizontal overflow on mobile.');
  }
  await page.screenshot({ path: `${screens}/landing-mobile.png`, fullPage: true });
  await page.getByRole('link', { name: 'Explore the project room' }).click();
  await page.getByRole('heading', { name: 'Your projects' }).waitFor();
  if (process.argv.includes('--write-image')) {
    const image = await readFile(new URL('../public/paper-workspace.png', import.meta.url));
    await page.setViewportSize({ width: 1200, height: 630 });
    await page.setContent(`<!doctype html><html><body style="margin:0;background:#f5f5ef;font-family:Arial,sans-serif;color:#20333a">
      <main style="height:630px;display:grid;grid-template-columns:420px 1fr;align-items:center;gap:24px;padding:36px;box-sizing:border-box">
        <section><div style="font-size:38px;font-weight:bold;letter-spacing:-3px">makerverse</div>
        <h1 style="font-size:62px;line-height:1.02;letter-spacing:-4px;margin:30px 0">Plan a craft in the browser</h1>
        <p style="font-size:23px;color:#345d61">Local prototype</p></section>
        <figure style="margin:0;border:2px solid #b8c8c5;background:#e2e8df"><img style="width:100%;display:block" src="data:image/png;base64,${image.toString('base64')}">
        <figcaption style="padding:12px;font-size:18px">Paper workspace sample · illustration only</figcaption></figure>
      </main></body></html>`);
    await page.locator('img').evaluate((img) => img.decode());
    await page.screenshot({ path: fileURLToPath(new URL('../public/og-makerverse.png', import.meta.url)) });
  } else {
    const response = await page.request.get('http://127.0.0.1:5198/og-makerverse.png');
    if (!response.ok()) throw new Error('Social image is missing.');
  }
  console.log('Landing desktop, mobile, keyboard navigation and project link checked.');
} finally {
  await browser?.close();
  await server.close();
}
