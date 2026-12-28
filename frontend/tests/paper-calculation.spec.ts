import { expect } from '@playwright/test';
import { test } from './auth-pacing';
import type { APIRequestContext } from '@playwright/test';
import { readFile } from 'node:fs/promises';

async function verificationToken(request: APIRequestContext, email: string) {
  const until = Date.now() + 30_000;
  while (Date.now() < until) {
    const response = await request.get('http://127.0.0.1:8025/api/v1/messages?start=0&limit=100');
    if (response.ok()) {
      const data = await response.json() as { messages?: Array<{ ID: string; Subject: string; To?: Array<{ Address: string }> }> };
      const message = data.messages?.find(m => m.Subject === 'Verify your MAKERVERSE account'
        && m.To?.some(to => to.Address.toLowerCase() === email.toLowerCase()));
      if (message) {
        const raw = await request.get(`http://127.0.0.1:8025/api/v1/message/${encodeURIComponent(message.ID)}/raw`);
        const token = /https:\/\/mailpit-test\.makerverse\.invalid\/#\/verify-email\?token=([A-Za-z0-9_-]{43})/.exec(await raw.text())?.[1];
        if (token) return token;
      }
    }
    await new Promise(resolve => setTimeout(resolve, 250));
  }
  throw new Error('Disposable verification email did not arrive.');
}

test('Paper calculates, validates, persists and exports real multi-copy files', async ({ page, request }) => {
  test.setTimeout(120_000);
  await page.goto('/#/paper-calculation');
  await page.goto('/#/auth');
  const email = `paper-${crypto.randomUUID()}@example.invalid`;
  await page.getByRole('button', { name: 'Create an account' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill('Makerverse-Paper-E2E-20261213!');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  const token = await verificationToken(request, email);
  await page.goto(`/#/verify-email?token=${encodeURIComponent(token)}`);
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await page.goto('/#/paper-calculation');
  await expect(page.getByRole('heading', { name: 'Paper Studio' })).toBeVisible();
  await page.getByLabel('Describe your Paper model').fill('triangular prism');
  await page.getByRole('button', { name: 'Suggest Paper templates' }).click();
  await expect(page.getByRole('status')).toContainText('Triangular prism');
  await page.getByRole('button', { name: 'Preview Triangular prism' }).click();
  await expect(page.getByLabel('Shape')).toHaveValue('CUBE');
  await page.getByRole('button', { name: 'Confirm and apply Paper template' }).click();
  await expect(page.getByLabel('Shape')).toHaveValue('TRIANGULAR_PRISM');
  await page.getByLabel('Shape').selectOption('TRIANGULAR_PRISM');
  await page.getByLabel('a (mm)', { exact: true }).fill('10');
  await page.getByLabel('b (mm)', { exact: true }).fill('20');
  await page.getByLabel('c (mm)', { exact: true }).fill('30');
  await page.getByRole('button', { name: 'Calculate Paper net' }).click();
  await expect(page.getByRole('status')).toContainText('Calculation failed');
  await page.getByLabel('Shape').selectOption('CUBE');
  await page.getByLabel('Copies').fill('3');
  await page.getByRole('button', { name: 'Calculate Paper net' }).click();
  await expect(page.getByText('Sheet fit: FITS')).toBeVisible();
  await expect(page.getByText('3 sheets for 3 copies')).toBeVisible();
  await page.getByRole('button', { name: 'Save Paper revision' }).click();
  await expect(page.getByRole('status')).toContainText('Paper revision saved');
  for (const [label, magic] of [['Export PDF', '%PDF'], ['Export SVG ZIP', 'PK']] as const) {
    const download = page.waitForEvent('download');
    await page.getByRole('button', { name: label }).click();
    const file = await download;
    const bytes = await readFile((await file.path())!);
    expect(bytes.subarray(0, magic.length).toString()).toBe(magic);
    if (magic === '%PDF') expect(bytes.toString('ascii')).toContain('/Count 3');
    else {
      expect(bytes.toString('latin1')).toContain('sheet-003.svg');
      expect(bytes.toString('latin1')).toContain('manifest.json');
    }
  }
  await page.setViewportSize({ width: 390, height: 844 });
  await expect(page.getByLabel('Shape')).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(390);
});
