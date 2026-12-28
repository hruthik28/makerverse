import { expect, type APIRequestContext, type Page } from '@playwright/test';
import { paceAuthRequests, test } from './auth-pacing';

async function register(page: Page, request: APIRequestContext, email: string) {
  await page.goto('/#/auth');
  await page.getByRole('button', { name: 'Create an account' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill('Makerverse-Shared-Disposable-2026!');
  await page.getByRole('button', { name: 'Create account' }).click();
  await expect(page.getByRole('status')).toContainText('If this address can be registered');
  const deadline = Date.now() + 30_000;
  let token: string | undefined;
  while (!token && Date.now() < deadline) {
    const response = await request.get('http://127.0.0.1:8025/api/v1/messages?start=0&limit=100');
    const inbox = await response.json() as { messages: Array<{ ID: string; Subject: string; To: Array<{ Address: string }> }> };
    const message = inbox.messages.find(m => m.Subject === 'Verify your MAKERVERSE account'
      && m.To.some(to => to.Address.toLowerCase() === email.toLowerCase()));
    if (message) {
      const raw = await request.get(`http://127.0.0.1:8025/api/v1/message/${encodeURIComponent(message.ID)}/raw`);
      token = /#\/verify-email\?token=([A-Za-z0-9_-]{43})/.exec(await raw.text())?.[1];
    }
    if (!token) await new Promise(resolve => setTimeout(resolve, 250));
  }
  if (!token) throw new Error('Disposable verification mail did not arrive.');
  await page.goto(`/#/verify-email?token=${encodeURIComponent(token)}`);
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
}

test('shared project access, assistance, workflow transitions and revocation', async ({ page, browser, request }) => {
  test.setTimeout(180_000);
  const owner = `owner-${crypto.randomUUID()}@example.invalid`;
  const member = `member-${crypto.randomUUID()}@example.invalid`;
  const other = await browser.newContext();
  await paceAuthRequests(other);
  const memberPage = await other.newPage();
  try {
    await register(page, request, owner);
    await register(memberPage, request, member);
    const csrf = await page.request.get('/api/v1/auth/csrf');
    const { csrfToken } = await csrf.json() as { csrfToken: string };
    const deadline = new Date(Date.now() + 60_000).toISOString().replace(/(\.\d{3})Z$/, (_, ms: string) => `${ms}000Z`);
    const created = await page.request.post('/api/v1/projects', {
      headers: { 'X-CSRF-TOKEN': csrfToken, 'Mutation-Not-After': deadline, Origin: 'http://127.0.0.1:5173' },
      data: { operationId: crypto.randomUUID(), name: 'Shared test project', studio: 'PAPER' },
    });
    expect(created.ok()).toBeTruthy();
    const { project: { projectId: id } } = await created.json() as { project: { projectId: string } };
    await page.goto(`/#/projects/${id}?mode=live`);
    await expect(page.getByRole('heading', { name: 'Project collaboration' })).toBeVisible();
    await page.getByLabel('Email address').fill(member);
    await page.getByLabel('Access role').selectOption('EDITOR');
    await page.getByRole('button', { name: 'Grant access' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Access updated' })).toBeVisible();
    await memberPage.goto(`/#/projects/${id}?mode=live`);
    await expect(memberPage.getByText('Your access: EDITOR')).toBeVisible();
    await expect(memberPage.getByRole('button', { name: 'Rename project' })).toHaveCount(0);
    await memberPage.getByLabel('Assistance message').fill('Please review the signatures.');
    await memberPage.getByRole('button', { name: 'Post message' }).click();
    await expect(memberPage.getByText('Please review the signatures.')).toBeVisible();
    await memberPage.getByLabel('Workflow item title').fill('Review signatures');
    await memberPage.getByRole('button', { name: 'Create workflow item' }).click();
    await memberPage.getByRole('button', { name: 'Start Review signatures' }).click();
    await memberPage.getByRole('button', { name: 'Complete Review signatures' }).click();
    await expect(memberPage.getByText('Review signatures · DONE')).toBeVisible();
    await page.getByRole('button', { name: /Revoke access for/ }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Access revoked' })).toBeVisible();
    await memberPage.reload();
    await expect(memberPage.getByRole('heading', { name: 'Project not found' })).toBeVisible();
  } finally { await other.close(); }
});
