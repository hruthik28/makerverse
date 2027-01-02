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


test('disposable Paper workspace validates, saves, reopens, exports and isolates revisions', async ({ page, request }) => {
  test.setTimeout(180_000);
  const email = `paper-workspace-${crypto.randomUUID()}@example.invalid`;
  const other = `paper-other-${crypto.randomUUID()}@example.invalid`;
  const password = 'Makerverse-Paper-workspace-20270102!';
  async function register(address: string) {
    await page.goto('/#/auth');
    await page.getByRole('button', { name: 'Create an account' }).click();
    await page.getByLabel('Email address').fill(address);
    await page.getByLabel('Password').fill(password);
    await page.getByRole('button', { name: 'Create account' }).click();
    await expect(page.getByRole('status')).toContainText('If this address can be registered');
    const token = await verificationToken(request, address);
    await page.goto(`/#/verify-email?token=${encodeURIComponent(token)}`);
    await page.getByRole('button', { name: 'Verify email' }).click();
    await expect(page.getByRole('status')).toContainText('Your email is verified and you are signed in');
  }

  await register(email);
  await page.goto('/#/paper-workspace');
  await expect(page.getByRole('region', { name: 'Paper catalogue' })).toBeVisible();
  for (const family of ['Cuboid', 'Triangular prism', 'Square pyramid', 'Cube']) {
    await page.getByRole('button', { name: family, exact: true }).click();
    await expect(page.getByRole('button', { name: 'Save Paper project' })).toBeEnabled();
    await expect(page.getByRole('heading', { name: 'Print assessment' })).toBeVisible();
  }
  const edge = page.getByLabel('edge', { exact: true });
  await edge.fill('0');
  await expect(page.getByRole('button', { name: 'Save Paper project' })).toBeDisabled();
  await edge.fill('25.0');
  await expect(page.getByRole('button', { name: 'Save Paper project' })).toBeEnabled();
  await page.getByLabel('Project name').fill('Disposable Paper integration');
  await page.getByRole('button', { name: 'Save Paper project' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Saved revision' })).toContainText('Project ID:');
  const notice = await page.getByRole('status').filter({ hasText: 'Saved revision' }).innerText();
  const id = /Project ID: ([0-9a-f-]{36})/.exec(notice)?.[1];
  expect(id).toBeTruthy();
  // A changed placement is not part of the saved revision and cannot be exported.
  await page.getByRole('button', { name: 'Rotate 90°' }).click();
  await expect(page.getByRole('button', { name: 'Download PDF' })).toBeDisabled();
  await page.getByRole('button', { name: 'Undo' }).click();
  await expect(page.getByRole('button', { name: 'Download PDF' })).toBeEnabled();
  await edge.fill('30.0');
  // The server commits the revision, but the browser loses the response.
  await page.route('**/canvas-v2/revisions', async route => {
    const response = await route.fetch();
    expect(response.ok()).toBeTruthy();
    await route.abort('failed');
  }, { times: 1 });
  await page.getByRole('button', { name: 'Save Paper project' }).click();
  await expect(page.getByRole('button', { name: 'Check Paper save outcome' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'Save Paper project' })).toBeDisabled();
  await page.getByRole('button', { name: 'Check Paper save outcome' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Saved revision' })).toContainText('Saved revision 3');
  await page.getByRole('button', { name: 'Revision 2', exact: true }).click();
  await expect(page.getByRole('button', { name: 'Restore as new revision' })).toBeVisible();
  await page.getByRole('button', { name: 'Restore as new revision' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Restored revision' })).toContainText('revision 4');
  for (const [label, extension] of [['Download PDF', '.pdf'], ['Download SVG ZIP', '.zip']]) {
    const download = page.waitForEvent('download');
    await page.getByRole('button', { name: label }).click();
    const file = await download;
    expect(file.suggestedFilename()).toMatch(new RegExp(extension + '$'));
    const stream = await file.createReadStream();
    const chunks: Buffer[] = [];
    for await (const chunk of stream) chunks.push(Buffer.from(chunk));
    const bytes = Buffer.concat(chunks);
    expect(bytes.subarray(0, extension === '.pdf' ? 4 : 2).toString()).toBe(extension === '.pdf' ? '%PDF' : 'PK');
  }
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Sign out' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await page.goto('/#/paper-workspace');
  // Old browser-local view data must not override the server's saved canvas.
  await page.evaluate(projectId => localStorage.setItem('makerverse-paper-view:' + projectId,
    JSON.stringify({ x: 11, y: 12, rotation: 180 })), id!);
  await page.getByLabel('Project ID').fill(id!);
  await page.getByRole('button', { name: 'Open Paper project' }).click();
  await expect(page.getByRole('status').filter({ hasText: 'Opened revision' })).toContainText('4');
  await expect(page.getByText(/Position 105, 148.5 mm · 0°/)).toBeVisible();
  await page.reload();
  await page.getByLabel('Project ID').fill(id!);
  await page.getByRole('button', { name: 'Open Paper project' }).click();
  await expect(page.getByRole('button', { name: 'Revision 2', exact: true })).toBeVisible();
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Sign out' }).click();
  await register(other);
  const denied = await page.evaluate(async projectId => {
    const response = await fetch('/api/v1/paper/workspace/projects/' + projectId, { credentials: 'same-origin' });
    const history = await fetch('/api/v1/paper/workspace/projects/' + projectId + '/canvas-v2/revisions/2', { credentials: 'same-origin' });
    return [response.status, history.status];
  }, id!);
  expect(denied).toEqual([404, 404]);
});
