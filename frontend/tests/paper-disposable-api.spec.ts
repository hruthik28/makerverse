import { expect } from '@playwright/test';
import { test } from './auth-pacing';
import type { APIRequestContext } from '@playwright/test';

const MAILPIT = 'http://127.0.0.1:8025';
const verificationLink = /https:\/\/mailpit-test\.makerverse\.invalid\/#\/verify-email\?token=([A-Za-z0-9_-]{43})/;

async function verificationToken(request: APIRequestContext, email: string): Promise<string> {
  const until = Date.now() + 30_000;
  while (Date.now() < until) {
    const response = await request.get(`${MAILPIT}/api/v1/messages?start=0&limit=100`);
    if (response.ok()) {
      const mailbox = await response.json() as { messages?: Array<{ ID: string; Subject: string; To?: Array<{ Address: string }> }> };
      const message = mailbox.messages?.find((candidate) => candidate.Subject === 'Verify your MAKERVERSE account'
        && candidate.To?.some((recipient) => recipient.Address.toLowerCase() === email.toLowerCase()));
      if (message) {
        const raw = await request.get(`${MAILPIT}/api/v1/message/${encodeURIComponent(message.ID)}/raw`);
        if (raw.ok()) {
          const token = verificationLink.exec(await raw.text())?.[1];
          if (token) return token;
        }
      }
    }
    await new Promise((resolve) => setTimeout(resolve, 250));
  }
  throw new Error('Disposable verification message was not available.');
}

test('disposable Paper HTTP integration creates and saves through an authenticated browser session', async ({ page, request }) => {
  test.setTimeout(90_000);
  const email = `paper-http-${crypto.randomUUID()}@example.invalid`;
  const password = 'Makerverse-Paper-http-20261215!';

  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Create an account' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');

  const token = await verificationToken(request, email);
  await page.goto(`/#/verify-email?token=${encodeURIComponent(token)}`);
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('status')).toContainText('Your email is verified and you are signed in');

  const result = await page.evaluate(async () => {
    const csrfResponse = await fetch('/api/v1/auth/csrf', { credentials: 'same-origin', cache: 'no-store' });
    const csrf = await csrfResponse.json() as { csrfToken: string };
    const deadline = new Date(Date.now() + 60_000).toISOString().replace(/\.(\d{3})Z$/, (_, millis: string) => `.${millis}000Z`);
    const operationId = crypto.randomUUID();
    const created = await fetch('/api/v1/projects', {
      method: 'POST', credentials: 'same-origin', cache: 'no-store',
      headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': csrf.csrfToken, 'Mutation-Not-After': deadline },
      body: JSON.stringify({ operationId, name: 'Browser Paper draft', studio: 'PAPER' }),
    });
    const project = await created.json() as { project?: { projectId: string }; revision?: { version: number; configuration: unknown } };
    const saved = await fetch(`/api/v1/projects/${project.project?.projectId}/configuration`, {
      method: 'PUT', credentials: 'same-origin', cache: 'no-store',
      headers: { 'Content-Type': 'application/json', 'X-CSRF-TOKEN': csrf.csrfToken, 'Mutation-Not-After': deadline },
      body: JSON.stringify({ requestId: crypto.randomUUID(), expectedVersion: 1, studioSchemaVersion: 1,
        derivationVersion: 'PAPER-GEOMETRY-NET-1', template: null,
        configuration: { studio: 'PAPER', modelFamily: 'CUBE', dimensions: { unit: 'mm', parameters: { edge: '25.0' } } } }),
    });
    const savedBody = await saved.json() as { project?: { projectId: string; currentVersion: number }; revision?: { version: number; configuration: { studio: string; modelFamily: string } } };
    return { createStatus: created.status, projectId: project.project?.projectId,
      initialVersion: project.revision?.version, initialConfiguration: project.revision?.configuration,
      saveStatus: saved.status, savedProjectId: savedBody.project?.projectId,
      savedCurrentVersion: savedBody.project?.currentVersion, savedVersion: savedBody.revision?.version,
      savedStudio: savedBody.revision?.configuration.studio, savedFamily: savedBody.revision?.configuration.modelFamily,
      saveCacheControl: saved.headers.get('cache-control') };
  });

  expect(result).toMatchObject({
    createStatus: 201,
    initialVersion: 1,
    initialConfiguration: { studio: 'PAPER' },
    saveStatus: 200,
    savedCurrentVersion: 2,
    savedVersion: 2,
    savedStudio: 'PAPER',
    savedFamily: 'CUBE',
    saveCacheControl: 'no-store',
  });
  expect(result.projectId).toBeTruthy();
  expect(result.savedProjectId).toBe(result.projectId);
});
