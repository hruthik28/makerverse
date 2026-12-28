import { expect } from '@playwright/test';
import { test } from './auth-pacing';
import type { APIRequestContext } from '@playwright/test';
import { readFile } from 'node:fs/promises';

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

test('Paper saves, reopens and exports a real connected net', async ({ page, request }) => {
  test.setTimeout(180_000);
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Create an account' }).click();
  const email = `paper-studio-${crypto.randomUUID()}@example.invalid`;
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill('Makerverse-Paper-Studio-E2E-20261228!');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  await page.goto('/#/verify-email?token=' + encodeURIComponent(await tokenFor(request, email)));
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await page.goto('/#/paper-studio');
  await page.getByLabel('Shape').selectOption('TRIANGULAR_PRISM');
  await expect(page.getByRole('img', { name: 'Calculated Paper net' })).toBeVisible();
  await expect(page.getByText('Layout fits.')).toBeVisible();
  await page.getByRole('button', { name: 'Save revision' }).click();
  await expect(page.getByRole('status')).toContainText('Revision saved.');
  const projectId = await page.getByText(/^Project [0-9a-f-]+, revision 2$/).textContent();
  const id = projectId?.match(/Project ([0-9a-f-]+)/)?.[1];
  expect(id).toBeTruthy();
  await page.reload();
  await page.getByLabel('Project ID').fill(id!);
  await page.getByLabel('Revision', { exact: true }).fill('2');
  await page.getByRole('button', { name: 'Reopen revision' }).click();
  await expect(page.getByRole('status')).toContainText('Revision reopened');
  await expect(page.getByLabel('Shape')).toHaveValue('TRIANGULAR_PRISM');
  for (const [label, signature] of [['Download PDF', '%PDF'], ['Download SVG ZIP', 'PK']] as const) {
    const downloadPromise = page.waitForEvent('download');
    await page.getByRole('button', { name: label }).click();
    const download = await downloadPromise;
    const path = await download.path();
    expect(path).toBeTruthy();
    expect((await readFile(path!)).subarray(0, signature.length).toString()).toBe(signature);
  }
  await page.goto('/#/studio-templates');
  await page.getByLabel('Template name').fill('cube');
  await page.getByRole('button', { name: 'Suggest' }).click();
  await page.getByRole('button', { name: 'Cube (version 1)' }).click();
  await page.getByLabel('Project ID').fill(id!);
  await page.getByLabel('Current revision').fill('2');
  await page.getByRole('button', { name: 'Load project configuration' }).click();
  await expect(page.getByLabel('Proposed configuration')).toBeVisible();
  await page.getByLabel('Confirm this change creates a new revision').check();
  await page.getByRole('button', { name: 'Apply confirmed template' }).click();
  await expect(page.getByRole('status')).toContainText('Template applied as revision 3');
  await page.reload();
  await page.goto('/#/paper-studio');
  await page.getByLabel('Project ID').fill(id!);
  await page.getByLabel('Revision', { exact: true }).fill('3');
  await page.getByRole('button', { name: 'Reopen revision' }).click();
  await expect(page.getByRole('status')).toContainText('Revision reopened');
  await expect(page.getByLabel('Shape')).toHaveValue('CUBE');
  await page.getByLabel('Revision', { exact: true }).fill('2');
  await page.getByRole('button', { name: 'Reopen revision' }).click();
  await expect(page.getByLabel('Shape')).toHaveValue('TRIANGULAR_PRISM');
  page.once('dialog', dialog => void dialog.accept());
  await page.getByRole('button', { name: 'Restore as new revision' }).click();
  await expect(page.getByText('Revision restored. Reopen the new revision.')).toBeVisible();
  await page.getByRole('button', { name: 'Reopen revision' }).click();
  await expect(page.getByText(`Project ${id}, revision 4`)).toBeVisible();
  await page.goto(`/#/projects/${id}?mode=live`);
  await expect(page.getByRole('heading', { name: 'Paper project' })).toBeVisible();
  page.once('dialog', dialog => void dialog.accept());
  await page.getByRole('button', { name: 'Archive project' }).click();
  await expect(page).toHaveURL(/#\/projects\?mode=live$/);
  expect((await page.request.get(`/api/v1/projects/${id}`)).status()).toBe(404);
});

test('Book and Brick restore historical revisions without replacing history', async ({ page, request }) => {
  test.setTimeout(180_000);
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Create an account' }).click();
  const email = `restore-${crypto.randomUUID()}@example.invalid`;
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill('Makerverse-Restore-E2E-20261228!');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  await page.goto('/#/verify-email?token=' + encodeURIComponent(await tokenFor(request, email)));
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();

  await page.goto('/#/book-calculation');
  await page.getByRole('button', { name: 'A5 saddle notebook' }).click();
  await page.getByRole('button', { name: 'Calculate Book' }).click();
  await page.getByRole('button', { name: 'Save Book project' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Project ID:' })).toBeVisible();
  await page.getByLabel('Paper thickness (mm)').fill('0.15');
  await page.getByRole('button', { name: 'Save new revision' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'revision 2' })).toBeVisible();
  await page.getByLabel('Revision number').fill('1');
  await page.getByRole('button', { name: 'Reopen Book' }).click();
  page.once('dialog', dialog => void dialog.accept());
  await page.getByRole('button', { name: 'Restore as new revision' }).click();
  await expect(page.getByLabel('Revision number')).toHaveValue('3');
  await page.getByRole('button', { name: 'Reopen Book' }).click();
  await expect(page.getByText(/Project [0-9a-f-]+ · revision 3/)).toBeVisible();

  await page.goto('/#/brick-calculation');
  await page.getByRole('button', { name: 'Start empty design' }).click();
  await page.getByRole('button', { name: 'Add placement' }).click();
  await page.getByRole('button', { name: 'Calculate Brick design' }).click();
  await page.getByRole('button', { name: 'Save as Brick project' }).click();
  await expect(page.getByText(/Saved project .* revision 1/)).toBeVisible();
  await page.getByRole('button', { name: 'Save new revision (current 1)' }).click();
  await expect(page.getByText(/Saved project .* revision 2/)).toBeVisible();
  await page.getByLabel('Brick revision number').fill('1');
  await page.getByRole('button', { name: 'Reopen saved revision' }).click();
  page.once('dialog', dialog => void dialog.accept());
  await page.getByRole('button', { name: 'Restore as new revision' }).click();
  await expect(page.getByLabel('Brick revision number')).toHaveValue('3');
  await page.getByRole('button', { name: 'Reopen saved revision' }).click();
  await expect(page.getByText('Opened revision 3 using T10-GENERIC-CANDIDATE-1.', { exact: true })).toBeVisible();
});
