import AxeBuilder from '@axe-core/playwright';
import { chromium, expect, type Page, type APIRequestContext } from '@playwright/test';
import { paceAuthRequests, test } from './auth-pacing';
import { mkdtemp, mkdir, writeFile, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import path from 'node:path';

const origin = 'http://127.0.0.1:5173';
const evidence = process.env.MAKERVERSE_QA_EVIDENCE;

async function signInDisposable(page: Page, request: APIRequestContext) {
  const email = `qa-${crypto.randomUUID()}@example.invalid`;
  const password = `${crypto.randomUUID()}-QA!`;
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Create an account' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  let token: string | undefined;
  await expect.poll(async () => {
    const list = await request.get('http://127.0.0.1:8025/api/v1/messages?start=0&limit=100');
    if (!list.ok()) return false;
    const body = await list.json() as { messages?: Array<{ ID: string; Subject: string; To?: Array<{ Address: string }> }> };
    const mail = body.messages?.find(m => m.Subject === 'Verify your MAKERVERSE account'
      && m.To?.some(to => to.Address.toLowerCase() === email));
    if (!mail) return false;
    const raw = await request.get(`http://127.0.0.1:8025/api/v1/message/${encodeURIComponent(mail.ID)}/raw`);
    token = /#\/verify-email\?token=([A-Za-z0-9_-]{43})/.exec(await raw.text())?.[1];
    return Boolean(token);
  }, { timeout: 30_000 }).toBe(true);
  await page.goto(`/#/verify-email?token=${encodeURIComponent(token!)}`);
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  return { email, password };
}

async function capture(page: Page, name: string, extra: Record<string, unknown> = {}) {
  if (!evidence) return;
  await mkdir(evidence, { recursive: true });
  if (name.includes('native-zoom')) {
    await page.evaluate(async () => {
      window.scrollTo({ top: 0, behavior: 'instant' });
      await new Promise<void>(resolve => requestAnimationFrame(() => requestAnimationFrame(() => resolve())));
    });
  }
  const metrics = await page.evaluate(() => ({
    width: innerWidth, height: innerHeight, dpr: devicePixelRatio,
    documentWidth: document.documentElement.scrollWidth,
    documentHeight: document.documentElement.scrollHeight,
    bodyHeight: document.body.scrollHeight, scrollX, scrollY,
  }));
  await writeFile(path.join(evidence, `${name}.json`), JSON.stringify({ ...metrics, ...extra }, null, 2));
  await writeFile(path.join(evidence, `${name}.aria.txt`), await page.locator('body').ariaSnapshot());
  if (!name.includes('native-zoom')) {
    await page.screenshot({ path: path.join(evidence, `${name}.png`),
      fullPage: !name.includes('touch'), timeout: 15_000 });
  }
}

async function axe(page: Page) {
  const result = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
  expect(result.violations.map(({ id, nodes }) => ({ id, targets: nodes.map(n => n.target) }))).toEqual([]);
}

async function reflow(page: Page) {
  const sizes = await page.evaluate(() => ({ viewport: innerWidth, document: document.documentElement.scrollWidth }));
  expect(sizes.document).toBeLessThanOrEqual(sizes.viewport);
}

test('live studios expose accessible controls and support tablet touch and responsive reflow', async ({ page, request, browser }) => {
  test.setTimeout(180_000);
  const errors: string[] = [];
  const network: string[] = [];
  const consoleMessages: string[] = [];
  page.on('pageerror', e => errors.push(e.message));
  page.on('console', message => {
    if (['error', 'warning'].includes(message.type())) consoleMessages.push(`${message.type()}: ${message.text()}`);
  });
  page.on('requestfailed', request => network.push(`${request.method()} ${new URL(request.url()).pathname} ${request.failure()?.errorText}`));
  page.on('response', r => {
    if (r.status() >= 400) network.push(`${r.request().method()} ${new URL(r.url()).pathname} ${r.status()}`);
  });
  await signInDisposable(page, request);
  await page.goto('/#/projects?mode=live');
  await expect(page.getByRole('heading', { name: 'Your saved projects' })).toBeVisible();
  const form = page.getByRole('form', { name: 'Create project shell' });
  await expect(form.getByRole('button', { name: 'Create project shell' })).toBeDisabled();
  await form.getByLabel('Project name').fill('Accessibility review');
  await form.getByLabel('Studio').selectOption('BOOK');
  await form.getByRole('button', { name: 'Create project shell' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Project shell created' })).toBeVisible();
  await capture(page, 'projects-desktop', { browser: browser.version(), method: 'Playwright desktop viewport' });
  await axe(page);
  await page.goto('/#/book-calculation');
  await expect(page.getByRole('heading', { name: 'Book calculation' })).toBeVisible();
  await expect(page.getByLabel('Binding')).toBeVisible();
  await capture(page, 'book-desktop', { browser: browser.version() });
  await axe(page);
  await page.getByRole('button', { name: 'A5 saddle notebook', exact: true }).click();
  await page.getByLabel('Trim width (mm)').fill('1.001');
  await page.getByRole('button', { name: 'Calculate Book' }).click();
  await expect(page.getByLabel('Trim width (mm)')).toHaveAttribute('aria-invalid', 'true');
  await expect(page.getByLabel('Trim width (mm)')).toHaveAccessibleDescription(/valid value/);
  await expect(page.getByRole('heading', { name: 'Calculation results' })).toHaveCount(0);
  await capture(page, 'book-invalid', { browser: browser.version() });
  await page.goto('/#/brick-calculation');
  await expect(page.getByRole('heading', { name: 'Brick calculation' })).toBeVisible();
  await page.getByRole('button', { name: 'Start empty design' }).click();
  await expect(page.getByRole('button', { name: 'Calculate Brick design' })).toBeDisabled();
  await capture(page, 'brick-desktop', { browser: browser.version() });
  await axe(page);
  for (const [route, name] of [['book-calculation', 'book'], ['brick-calculation', 'brick']] as const) {
    await page.goto(`/#/${route}`);
    await expect(page.getByRole('heading', { name: name === 'book' ? 'Book calculation' : 'Brick calculation' })).toBeVisible();
    if (name === 'brick') await expect(page.getByRole('button', { name: 'Load House demo' })).toBeEnabled();
    for (const width of [1024, 768, 390, 320]) {
      await page.setViewportSize({ width, height: 900 });
      await capture(page, `${name}-${width}`, { browser: browser.version(), method: 'viewport resize' });
      await reflow(page);
    }
    await page.setViewportSize({ width: 820, height: 1180 });
    const textSize = await page.addStyleTag({ content: 'html { font-size: 200% !important; }' });
    await capture(page, `${name}-text-200`, { browser: browser.version(), method: 'root font size 200 percent' });
    await reflow(page);
    await textSize.evaluate(element => element.remove());
  }
  if (evidence) await writeFile(path.join(evidence, 'browser-events.json'), JSON.stringify({ pageErrors: errors, consoleMessages, network }, null, 2));
  expect(errors).toEqual([]);
  const touch = await browser.newContext({ baseURL: origin, viewport: { width: 820, height: 1180 }, hasTouch: true, isMobile: true,
    storageState: await page.context().storageState() });
  await paceAuthRequests(touch);
  try {
    const tablet = await touch.newPage();
    const touchTrace: string[] = [];
    tablet.on('response', response => {
      if (new URL(response.url()).pathname.startsWith('/api/')) touchTrace.push(`${response.request().method()} ${new URL(response.url()).pathname} ${response.status()}`);
    });
    tablet.on('requestfailed', req => touchTrace.push(`${new URL(req.url()).pathname} ${req.failure()?.errorText}`));
    tablet.setDefaultTimeout(30_000);
    tablet.setDefaultNavigationTimeout(15_000);
    await tablet.goto('/#/book-calculation', { waitUntil: 'domcontentloaded' });
    await tablet.getByRole('button', { name: 'A6 sewn booklet', exact: true }).tap({ timeout: 12_000 });
    await expect(tablet.getByLabel('Binding')).toHaveValue('PAMPHLET_STITCH');
    await tablet.getByRole('button', { name: 'Calculate Book' }).tap();
    await expect(tablet.getByRole('heading', { name: 'Calculation results' })).toBeVisible();
    await capture(tablet, 'book-touch', { browser: browser.version(), method: 'emulated touch' });
    const brickTablet = await touch.newPage();
    brickTablet.on('response', response => {
      if (new URL(response.url()).pathname.startsWith('/api/')) touchTrace.push(`brick ${response.request().method()} ${new URL(response.url()).pathname} ${response.status()}`);
    });
    brickTablet.on('requestfailed', req => touchTrace.push(`brick ${new URL(req.url()).pathname} ${req.failure()?.errorText}`));
    brickTablet.setDefaultTimeout(30_000);
    await brickTablet.goto('/#/brick-calculation', { waitUntil: 'domcontentloaded' });
    const demo = brickTablet.getByRole('button', { name: 'Load House demo' });
    try { await expect(demo).toBeEnabled({ timeout: 15_000 }); }
    catch (error) {
      console.log('Tablet diagnostics', touchTrace, await brickTablet.locator('body').ariaSnapshot());
      throw error;
    }
    await demo.evaluate(element => element.scrollIntoView({ behavior: 'instant', block: 'center' }));
    await demo.tap();
    const calculate = brickTablet.getByRole('button', { name: 'Calculate Brick design' });
    await expect(calculate).toBeEnabled();
    await calculate.evaluate(element => element.scrollIntoView({ behavior: 'instant', block: 'center' }));
    await calculate.tap();
    await expect(brickTablet.getByRole('region', { name: 'Calculation results' })).toBeVisible();
    await capture(brickTablet, 'brick-touch', { browser: browser.version(), method: 'emulated touch' });
    await reflow(brickTablet);
  } finally { await touch.close(); }
});

test('prototype dialog supports keyboard dismissal and restores visible focus', async ({ page }) => {
  await page.goto('/');
  const trigger = page.getByRole('button', { name: 'Delete Folded study / cube' });
  await trigger.focus();
  await page.keyboard.press('Enter');
  const dialog = page.getByRole('dialog', { name: 'Delete Folded study / cube?' });
  await expect(dialog).toBeVisible();
  await expect(dialog.getByRole('button', { name: 'Keep project' })).toBeFocused();
  await capture(page, 'prototype-dialog', { method: 'keyboard, sample-only dialog' });
  await page.keyboard.press('Tab');
  await expect(dialog.getByRole('button', { name: 'Delete project' })).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);
  await expect(trigger).toBeFocused();
  expect(await trigger.evaluate(element => {
    const style = getComputedStyle(element);
    return element.matches(':focus-visible') && style.outlineStyle !== 'none' && parseFloat(style.outlineWidth) > 0;
  })).toBe(true);
});

test('revoked session blocks a real export and allows recovery after sign-in', async ({ page, request }) => {
  test.setTimeout(120_000);
  const account = await signInDisposable(page, request);
  await page.goto('/#/book-calculation');
  await page.getByRole('button', { name: 'A5 saddle notebook', exact: true }).click();
  await page.getByRole('button', { name: 'Calculate Book' }).click();
  await expect(page.getByRole('heading', { name: 'Calculation results' })).toBeVisible();
  await page.getByRole('button', { name: 'Save Book project' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Project ID:' })).toBeVisible();
  const id = await page.getByLabel('Project ID').inputValue();
  const accountTab = await page.context().newPage();
  try {
    await accountTab.goto('/#/auth');
    await accountTab.getByRole('button', { name: 'Sign out' }).click();
    await expect(accountTab.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
    const rejected = page.waitForResponse(r => r.request().method() === 'POST'
      && new URL(r.url()).pathname === `/api/v1/projects/${id}/exports`);
    await page.getByRole('button', { name: 'Download PDF' }).click();
    expect([401, 403]).toContain((await rejected).status());
    await expect(page.getByRole('alert')).toContainText('Export could not be completed');
    await accountTab.getByLabel('Email address').fill(account.email);
    await accountTab.getByLabel('Password').fill(account.password);
    await accountTab.getByRole('button', { name: 'Sign in' }).click();
    await expect(accountTab.getByRole('heading', { name: 'Your account' })).toBeVisible();
    await page.reload();
    await page.getByLabel('Project ID').fill(id);
    await page.getByLabel('Revision number').fill('1');
    await page.getByRole('button', { name: 'Reopen Book' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Opened revision 1' })).toBeVisible();
    const download = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Download PDF' }).click();
    expect((await download).suggestedFilename()).toContain('.pdf');
    await expect(page.getByRole('status').filter({ hasText: 'Export downloaded.' })).toBeVisible();
  } finally { await accountTab.close(); }
});

test('concurrent project edits reject a stale save and reload the real revision', async ({ page, request }) => {
  test.setTimeout(120_000);
  await signInDisposable(page, request);
  await page.goto('/#/projects?mode=live');
  const form = page.getByRole('form', { name: 'Create project shell' });
  await form.getByLabel('Project name').fill('Concurrent QA project');
  await form.getByLabel('Studio').selectOption('BOOK');
  const created = page.waitForResponse(r => new URL(r.url()).pathname === '/api/v1/project-shells' && r.request().method() === 'POST');
  await form.getByRole('button', { name: 'Create project shell' }).click();
  const response = await created;
  expect(response.status()).toBe(201);
  const { id } = await response.json() as { id: string };
  await page.goto(`/#/projects/${id}?mode=live`);
  const other = await page.context().newPage();
  try {
    await other.goto(`/#/projects/${id}?mode=live`);
    for (const tab of [page, other]) {
      await expect(tab.getByRole('heading', { name: 'Concurrent QA project' })).toBeVisible();
      await tab.getByRole('button', { name: 'Rename project' }).click();
      await expect(tab.getByLabel('Project name')).toBeFocused();
    }
    await page.getByLabel('Project name').fill('First saved name');
    await page.getByRole('button', { name: 'Save name' }).click();
    await expect(page.getByRole('status')).toContainText('Project name updated');
    await other.getByLabel('Project name').fill('Stale name');
    const conflict = other.waitForResponse(r => new URL(r.url()).pathname === `/api/v1/projects/${id}` && r.request().method() === 'PATCH');
    await other.getByRole('button', { name: 'Save name' }).click();
    expect((await conflict).status()).toBe(409);
    await expect(other.getByRole('alert')).toContainText('This project changed since it was loaded');
    await other.getByRole('button', { name: 'Reload project' }).click();
    await expect(other.getByRole('heading', { name: 'First saved name' })).toBeVisible();
  } finally { await other.close(); }
});

test('native Chromium tab zoom preserves studio access at 200 and 400 percent', async ({ page, request }) => {
  test.setTimeout(180_000);
  await signInDisposable(page, request);
  const root = await mkdtemp(path.join(tmpdir(), 'makerverse-qa-zoom-'));
  const extension = path.join(root, 'extension');
  await mkdir(extension);
  await writeFile(path.join(extension, 'manifest.json'), JSON.stringify({
    manifest_version: 3, name: 'Local QA zoom', version: '1.0', permissions: ['tabs'],
    // Chromium requires <all_urls> or activeTab for captureVisibleTab. This
    // extension exists only in the disposable test profile and captures the
    // explicitly checked loopback tab.
    host_permissions: ['<all_urls>'],
    background: { service_worker: 'worker.js' },
  }));
  await writeFile(path.join(extension, 'worker.js'), 'chrome.runtime.onInstalled.addListener(() => {});');
  const context = await chromium.launchPersistentContext(path.join(root, 'profile'), {
    channel: 'chromium', headless: true, viewport: null, deviceScaleFactor: undefined,
    ignoreDefaultArgs: ['--disable-extensions'],
    args: [`--disable-extensions-except=${extension}`, `--load-extension=${extension}`, '--window-size=1280,900'],
  });
  await paceAuthRequests(context);
  try {
    await context.addCookies(await page.context().cookies());
    const worker = context.serviceWorkers()[0] ?? await context.waitForEvent('serviceworker');
    const tab = context.pages()[0] ?? await context.newPage();
    await tab.goto(`${origin}/#/book-calculation`);
    await expect(tab.getByRole('heading', { name: 'Book calculation' })).toBeVisible();
    const initialWidth = await tab.evaluate(() => innerWidth);
    const tabId = await worker.evaluate(async () => {
      const chromeApi = (globalThis as unknown as { chrome: { tabs: { query: (q: object) => Promise<Array<{ id?: number; url?: string }>> } } }).chrome;
      const tabs = await chromeApi.tabs.query({});
      return tabs.find(t => t.url?.startsWith('http://127.0.0.1:5173'))?.id;
    });
    expect(tabId).toBeDefined();
    for (const zoom of [2, 4]) {
      const actual = await worker.evaluate(async ({ id, factor }) => {
        const api = (globalThis as unknown as { chrome: { tabs: {
          setZoom: (id: number, factor: number) => Promise<void>; getZoom: (id: number) => Promise<number>;
        } } }).chrome.tabs;
        await api.setZoom(id!, factor);
        return api.getZoom(id!);
      }, { id: tabId, factor: zoom });
      expect(actual).toBeCloseTo(zoom, 5);
      await expect.poll(async () => Math.abs(await tab.evaluate(() => innerWidth) - initialWidth / zoom)).toBeLessThanOrEqual(3);
      for (const [route, name] of [['book-calculation', 'book'], ['brick-calculation', 'brick']] as const) {
        await tab.goto(`${origin}/#/${route}`);
        await expect(tab.getByRole('heading', { name: name === 'book' ? 'Book calculation' : 'Brick calculation' })).toBeVisible();
        await capture(tab, `${name}-native-zoom-${zoom * 100}`, { browser: context.browser()?.version() ?? 'Chromium', method: 'chrome.tabs.setZoom', screenshotMethod: 'chrome.tabs.captureVisibleTab', zoom: actual, initialWidth });
        if (evidence) {
          // Chromium limits captureVisibleTab calls per second. Allow the quota
          // window to reset between native captures in this test profile.
          await new Promise(resolve => setTimeout(resolve, 1100));
          const dataUrl = await worker.evaluate(async (id) => {
            const api = (globalThis as unknown as { chrome: { tabs: {
              update: (id: number, options: { active: boolean }) => Promise<{ windowId: number; url?: string }>;
              captureVisibleTab: (windowId: number, options: { format: string }) => Promise<string>;
            } } }).chrome.tabs;
            const active = await api.update(id!, { active: true });
            if (!active.url?.startsWith('http://127.0.0.1:5173/')) throw new Error('Refusing to capture a non-local tab');
            return api.captureVisibleTab(active.windowId, { format: 'png' });
          }, tabId);
          await writeFile(path.join(evidence, `${name}-native-zoom-${zoom * 100}.png`),
            Buffer.from(dataUrl.split(',')[1], 'base64'));
        }
        await reflow(tab);
        await tab.getByRole('button', { name: name === 'book' ? 'A5 saddle notebook' : 'Load House demo', exact: true }).click();
        await tab.getByRole('button', { name: name === 'book' ? 'Calculate Book' : 'Calculate Brick design' }).click();
        await expect(tab.getByRole('region', { name: 'Calculation results' })).toHaveAttribute('aria-live', 'polite');
      }
    }
  } finally {
    await context.close();
    await rm(root, { recursive: true, force: true });
  }
});
