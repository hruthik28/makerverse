import AxeBuilder from '@axe-core/playwright';
import { expect } from '@playwright/test';
import { test } from './auth-pacing';
import type { APIRequestContext, Page } from '@playwright/test';
import { readFile, writeFile } from 'node:fs/promises';
import { pathToFileURL } from 'node:url';
import { inflateRawSync } from 'node:zlib';
import { captureVisual } from './visual-capture';

const MAILPIT = 'http://127.0.0.1:8025';
const verificationLink = /https:\/\/mailpit-test\.makerverse\.invalid\/#\/verify-email\?token=([A-Za-z0-9_-]{43})/;

async function verificationToken(request: APIRequestContext, email: string) {
  const deadline = Date.now() + 30_000;
  while (Date.now() < deadline) {
    const list = await request.get(`${MAILPIT}/api/v1/messages?start=0&limit=100`);
    if (list.ok()) {
      const mailbox = await list.json() as { messages?: Array<{ ID: string; Subject: string; To?: Array<{ Address: string }> }> };
      const message = mailbox.messages?.find((item) => item.Subject === 'Verify your MAKERVERSE account'
        && item.To?.some((recipient) => recipient.Address.toLowerCase() === email.toLowerCase()));
      if (message) {
        const raw = await request.get(`${MAILPIT}/api/v1/message/${encodeURIComponent(message.ID)}/raw`);
        const token = verificationLink.exec(await raw.text())?.[1];
        if (token) return token;
      }
    }
    await new Promise((resolve) => setTimeout(resolve, 250));
  }
  throw new Error('Disposable verification message did not arrive.');
}

async function fillValidBook(page: Page) {
  await page.getByLabel('Binding', { exact: true }).selectOption('SADDLE_STITCH');
  await page.getByLabel('Printed pages').selectOption('8');
  await page.getByLabel('Signature capacity').selectOption('8');
  await page.getByLabel('Trim width (mm)').fill('100');
  await page.getByLabel('Trim height (mm)').fill('140');
  await page.getByLabel('Sheet width (mm)').fill('200');
  await page.getByLabel('Sheet height (mm)').fill('140');
  for (const edge of ['Top', 'Right', 'Bottom', 'Left']) await page.getByLabel(`${edge} margin (mm)`).fill('0');
}

function unzipEntry(zip: Buffer, matches: (name: string) => boolean): Buffer {
  const end = zip.lastIndexOf(Buffer.from([0x50, 0x4b, 0x05, 0x06]));
  if (end < 0) throw new Error('ZIP directory missing');
  let offset = zip.readUInt32LE(end + 16);
  const count = zip.readUInt16LE(end + 10);
  for (let i = 0; i < count; i++) {
    if (zip.readUInt32LE(offset) !== 0x02014b50) throw new Error('Invalid ZIP directory');
    const method = zip.readUInt16LE(offset + 10);
    const size = zip.readUInt32LE(offset + 20);
    const nameLength = zip.readUInt16LE(offset + 28);
    const extraLength = zip.readUInt16LE(offset + 30);
    const commentLength = zip.readUInt16LE(offset + 32);
    const local = zip.readUInt32LE(offset + 42);
    const name = zip.subarray(offset + 46, offset + 46 + nameLength).toString('utf8');
    if (matches(name)) {
      const start = local + 30 + zip.readUInt16LE(local + 26) + zip.readUInt16LE(local + 28);
      const content = zip.subarray(start, start + size);
      if (method === 0) return content;
      if (method === 8) return inflateRawSync(content);
      throw new Error(`Unsupported ZIP compression ${method}`);
    }
    offset += 46 + nameLength + extraLength + commentLength;
  }
  throw new Error('Requested ZIP entry missing');
}

test('authenticated Book calculation displays both bindings, validation, fit and all supported tuples', async ({ page, request }) => {
  test.setTimeout(180_000);
  const unauthenticated = await page.request.post('/api/v1/book/calculations', {
    data: { bindingType: 'SADDLE_STITCH', printedPageCount: 8, signatureCapacity: 8 },
  });
  expect(unauthenticated.status()).toBe(401);

  await page.goto('/#/book-calculation');
  await expect(page.getByRole('heading', { name: 'Sign in to calculate a Book' })).toBeVisible();
  await page.getByRole('link', { name: 'Sign in' }).click();

  const email = `wp9-book-${crypto.randomUUID()}@example.invalid`;
  const password = 'Makerverse-Book-E2E-20261213!';
  await page.getByRole('button', { name: 'Create an account' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  const token = await verificationToken(request, email);
  await page.goto(`/#/verify-email?token=${encodeURIComponent(token)}`);
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await page.getByRole('link', { name: 'Back to projects' }).click();
  await expect(page.getByRole('heading', { name: 'Continue in a studio' })).toBeVisible();
  await page.getByRole('link', { name: /New project/ }).click();
  await page.getByRole('radio', { name: /Book Studio/ }).check();
  await page.getByRole('button', { name: 'Open studio' }).click();
  await expect(page.getByRole('heading', { name: 'Book calculation' })).toBeVisible();
  const templates = page.getByRole('region', { name: 'Studio templates' });
  await templates.getByLabel('Template name').fill('a6');
  await templates.getByRole('button', { name: 'Suggest' }).click();
  await expect(templates.getByText(/32 pages · pamphlet stitch/)).toBeVisible();
  await templates.getByRole('button', { name: 'Cancel' }).click();
  await templates.getByLabel('Browse templates').selectOption('A6');
  await expect(templates.getByRole('button', { name: 'Confirm and apply' })).toBeDisabled();
  await templates.getByLabel('I have reviewed these parameters').check();
  await templates.getByRole('button', { name: 'Confirm and apply' }).click();
  await expect(page.getByLabel('Binding', { exact: true })).toHaveValue('PAMPHLET_STITCH');
  await page.getByRole('button', { name: 'A5 saddle notebook' }).click();
  // Exercise the real authenticated form at narrow and tablet widths.
  for (const viewport of [{ width: 390, height: 844 }, { width: 900, height: 900 }]) {
    await page.setViewportSize(viewport);
    await expect(page.getByLabel('Trim width (mm)')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Calculate Book' })).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
    await captureVisual(page, `book-calculation-${viewport.width}`);
  }
  await page.setViewportSize({ width: 1440, height: 960 });
  await fillValidBook(page);
  await page.getByRole('button', { name: 'Calculate Book' }).click();
  await expect(page.getByRole('heading', { name: 'Calculation results' })).toBeVisible();
  await captureVisual(page, 'book-calculation-results');
  await expect(page.getByText('Fits this sheet')).toBeVisible();
  await expect(page.getByText('Printed pages', { exact: true })).toBeVisible();
  await expect(page.locator('.book-calc-totals dd').first()).toHaveText('8');
  await expect(page.getByText('Blank page slots', { exact: true }).locator('..').locator('dd')).toHaveText('0');
  await expect(page.getByRole('heading', { name: 'Assembly instructions' })).toBeVisible();

  await page.getByLabel('Binding', { exact: true }).selectOption('PAMPHLET_STITCH');
  await page.getByRole('button', { name: 'Calculate Book' }).click();
  await expect(page.getByRole('region', { name: 'Calculation results' }).getByText('Pamphlet stitch')).toBeVisible();
  await expect(page.getByText('Sewing-hole marks')).toBeVisible();

  await page.getByLabel('Trim width (mm)').fill('1.001');
  await page.getByRole('button', { name: 'Calculate Book' }).click();
  await expect(page.getByLabel('Trim width (mm)')).toHaveAttribute('aria-invalid', 'true');
  await expect(page.getByText('Enter a valid value.')).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Calculation results' })).toHaveCount(0);
  await page.getByLabel('Trim width (mm)').focus();
  await expect(page.getByLabel('Trim width (mm)')).toBeFocused();
  await captureVisual(page, 'book-invalid-dimension');

  await page.getByLabel('Trim width (mm)').fill('100');
  await page.getByLabel('Top margin (mm)').fill('1');
  await page.getByRole('button', { name: 'Calculate Book' }).click();
  await expect(page.getByText('Does not fit this sheet')).toBeVisible();
  await captureVisual(page, 'book-sheet-fit-failure');

  const tupleResults = await page.evaluate(async () => {
    const csrf = await fetch('/api/v1/auth/csrf', { credentials: 'same-origin', cache: 'no-store' });
    if (!csrf.ok) return { count: 0, failure: `csrf:${csrf.status}` };
    const { csrfToken } = await csrf.json() as { csrfToken: string };
    let count = 0;
    for (const bindingType of ['SADDLE_STITCH', 'PAMPHLET_STITCH']) {
      for (let printedPageCount = 8; printedPageCount <= 64; printedPageCount += 4) {
        for (let signatureCapacity = 8; signatureCapacity <= 64; signatureCapacity += 4) {
          const response = await fetch('/api/v1/book/calculations', {
            method: 'POST', credentials: 'same-origin', cache: 'no-store',
            headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': csrfToken },
            body: JSON.stringify({ bindingType, printedPageCount, signatureCapacity,
              trimWidthMm: '100', trimHeightMm: '140', sheetWidthMm: '200', sheetHeightMm: '140',
              margins: { topMm: '0', rightMm: '0', bottomMm: '0', leftMm: '0' } }),
          });
          if (!response.ok) return { count, failure: `${bindingType}:${printedPageCount}:${signatureCapacity}:${response.status}` };
          const result = await response.json() as { design: { imposition: { bindingType: string }; summary: { printedPageCount: number } }; sheetFit: { status: string } };
          if (result.design.imposition.bindingType !== bindingType || result.design.summary.printedPageCount !== printedPageCount
            || result.sheetFit.status !== 'FITS') return { count, failure: 'unexpected-derived-result' };
          count++;
        }
      }
    }
    return { count, failure: '' };
  });
  expect(tupleResults).toEqual({ count: 450, failure: '' });

  const axe = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
  expect(axe.violations.map(({ id, impact }) => ({ id, impact }))).toEqual([]);
});

test('Book demonstrations save, reopen, recalculate and export both bindings', async ({ page, request }, testInfo) => {
  test.setTimeout(180_000);
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Create an account' }).click();
  const email = `book-studio-${crypto.randomUUID()}@example.invalid`;
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill('Makerverse-Book-Studio-E2E-20261218!');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  const token = await verificationToken(request, email);
  await page.goto(`/#/verify-email?token=${encodeURIComponent(token)}`);
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await page.getByRole('link', { name: 'Calculate a Book' }).click();

  for (const demo of [
    { button: 'A5 saddle notebook', marks: 'Staple marks', binding: 'Saddle stitch' },
    { button: 'A6 sewn booklet', marks: 'Sewing-hole marks', binding: 'Pamphlet stitch' },
  ]) {
    await page.getByRole('button', { name: demo.button }).click();
    await page.getByRole('button', { name: 'Calculate Book' }).click();
    await expect(page.getByRole('heading', { name: demo.marks })).toBeVisible();
    await expect(page.getByRole('img', { name: 'Cover and spine layout' })).toBeVisible();
    await expect(page.getByRole('img', { name: 'FRONT sheet layout' }).first()).toBeVisible();
    await page.getByRole('button', { name: 'Save Book project' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Project ID:' })).toBeVisible();
    const id = await page.getByLabel('Project ID').inputValue();
    for (const [button, magic] of [['Download PDF', '%PDF'], ['Download SVG ZIP', 'PK']] as const) {
      const pending = page.waitForEvent('download');
      await page.getByRole('button', { name: button }).click();
      const download = await pending;
      const path = await download.path();
      expect(path).not.toBeNull();
      const bytes = await readFile(path!);
      expect(bytes.subarray(0, magic.length).toString()).toBe(magic);
      if (magic === 'PK') {
        const svg = unzipEntry(bytes, (name) => name.endsWith('-sheet-001.svg'));
        const file = testInfo.outputPath(`${id}-sheet.svg`);
        await writeFile(file, svg);
        const svgPage = await page.context().newPage();
        const url = pathToFileURL(file).href;
        await svgPage.goto(url);
        await expect(svgPage.locator('svg').first()).toHaveAttribute('width', demo.binding === 'Saddle stitch' ? '320mm' : '230mm');
        await expect(svgPage.locator('svg').first()).toHaveAttribute('height', demo.binding === 'Saddle stitch' ? '230mm' : '170mm');
        await expect(svgPage.locator('#front')).toHaveCSS('display', 'inline');
        await expect(svgPage.locator('#back')).toHaveCSS('display', 'none');
        await svgPage.goto(`${url}#back`);
        await expect(svgPage.locator('#back')).toHaveCSS('display', 'inline');
        await expect(svgPage.locator('#front')).toHaveCSS('display', 'none');
        await expect(svgPage.locator('#back > title')).toHaveText('BACK');
        await svgPage.close();
      }
    }
    await page.getByLabel('Project ID').fill(id);
    await page.getByLabel('Revision number').fill('1');
    await page.getByRole('button', { name: 'Reopen Book' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Opened revision 1' })).toBeVisible();
    await expect(page.getByRole('region', { name: 'Calculation results' }).getByText(demo.binding)).toBeVisible();
    const stale = demo.binding === 'Saddle stitch' ? await page.context().newPage() : null;
    if (stale) {
      await stale.goto('/#/book-calculation');
      await stale.getByLabel('Project ID').fill(id);
      await stale.getByLabel('Revision number').fill('1');
      await stale.getByRole('button', { name: 'Reopen Book' }).click();
      await expect(stale.getByRole('status').filter({ hasText: 'Opened revision 1' })).toBeVisible();
    }
    const thickness = page.getByLabel('Paper thickness (mm)');
    await thickness.fill('0.15');
    await expect(page.getByRole('button', { name: 'Download PDF' })).toBeDisabled();
    await expect(page.getByRole('heading', { name: 'Calculation results' })).toBeVisible();
    await page.getByRole('button', { name: 'Save new revision' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'revision 2' })).toBeVisible();
    if (stale) {
      await stale.getByLabel('Paper thickness (mm)').fill('0.2');
      await expect(stale.getByRole('heading', { name: 'Calculation results' })).toBeVisible();
      await stale.getByRole('button', { name: 'Save new revision' }).click();
      const recovery = stale.getByRole('region', { name: 'Revision conflict recovery' });
      await recovery.getByRole('button', { name: 'Review latest revision' }).click();
      await expect(recovery.getByText(/Saddle stitch · 24 pages · 148 × 210 mm trim/)).toBeVisible();
      await recovery.getByRole('button', { name: 'Keep draft' }).click();
      await expect(stale.getByLabel('Paper thickness (mm)')).toHaveValue('0.2');
      await recovery.getByRole('button', { name: 'Review latest revision' }).click();
      await recovery.getByRole('button', { name: 'Replace draft with saved revision' }).click();
      await expect(stale.getByLabel('Paper thickness (mm)')).toHaveValue('0.15');
      await stale.close();
    }
    await page.getByRole('button', { name: 'View revision history' }).click();
    const history = page.getByRole('list', { name: 'Book revision history' });
    await expect(history.getByRole('button', { name: /Revision 2 · current/ })).toBeVisible();
    await history.getByRole('button', { name: /Revision 1 ·/ }).click();
    await expect(page.getByRole('button', { name: 'Restore as new revision' })).toBeEnabled();
    await page.getByRole('button', { name: 'Restore as new revision' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'revision 3' })).toBeVisible();
    await page.getByRole('button', { name: 'View revision history' }).click();
    await expect(history.getByRole('button', { name: /Revision 3 · current/ })).toBeVisible();
  }
});
