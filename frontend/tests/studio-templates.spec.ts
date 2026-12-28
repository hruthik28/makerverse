import { expect } from '@playwright/test';
import { test } from './auth-pacing';
import type { APIRequestContext } from '@playwright/test';

async function tokenFor(request: APIRequestContext, email: string) {
  const deadline = Date.now() + 30_000;
  while (Date.now() < deadline) {
    const response = await request.get('http://127.0.0.1:8025/api/v1/messages?start=0&limit=100');
    if (response.ok()) {
      const body = await response.json() as { messages?: Array<{ ID: string; To?: Array<{ Address: string }> }> };
      const message = body.messages?.find(item => item.To?.some(to => to.Address.toLowerCase() === email));
      if (message) {
        const raw = await request.get('http://127.0.0.1:8025/api/v1/message/' + encodeURIComponent(message.ID) + '/raw');
        const token = /https:\/\/mailpit-test\.makerverse\.invalid\/#\/verify-email\?token=([A-Za-z0-9_-]{43})/.exec(await raw.text())?.[1];
        if (token) return token;
      }
    }
    await new Promise(resolve => setTimeout(resolve, 250));
  }
  throw new Error('Disposable verification message did not arrive.');
}

test('authenticated template suggestions require confirmation and do not mutate projects', async ({ page, request }) => {
  test.setTimeout(180_000);
  expect((await request.get('/api/v1/studio-templates/PAPER')).status()).toBe(401);
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Create an account' }).click();
  const email = `template-${crypto.randomUUID()}@example.invalid`;
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill('Makerverse-Template-E2E-20261228!');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  await page.goto('/#/verify-email?token=' + encodeURIComponent(await tokenFor(request, email)));
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await page.goto('/#/studio-templates');
  await page.getByLabel('Template name').fill('square pyramid');
  await page.getByRole('button', { name: 'Suggest' }).click();
  await page.getByRole('button', { name: 'Square pyramid (version 1)' }).click();
  await expect(page.getByText('Required inputs: baseEdge, height.')).toBeVisible();
  await page.getByRole('button', { name: 'Confirm template selection' }).click();
  await expect(page.getByRole('status')).toContainText('No project was changed');
  await page.getByLabel('Studio').selectOption('BOOK');
  await page.getByRole('button', { name: 'Suggest' }).click();
  await expect(page.getByRole('status')).toContainText('No supported match');
});
