import AxeBuilder from '@axe-core/playwright';
import { expect } from '@playwright/test';
import { paceAuthRequests, test } from './auth-pacing';
import type { APIRequestContext } from '@playwright/test';
import { captureVisual } from './visual-capture';

const MAILPIT = 'http://127.0.0.1:8025';
const verifyPattern = /https:\/\/mailpit-test\.makerverse\.invalid\/#\/verify-email\?token=([A-Za-z0-9_-]{43})/;
const resetPattern = /https:\/\/mailpit-test\.makerverse\.invalid\/#\/reset-password\?token=([A-Za-z0-9_-]{43})/;

async function waitForToken(request: APIRequestContext, email: string, subject: string, linkPattern: RegExp) {
  const deadline = Date.now() + 30_000;
  while (Date.now() < deadline) {
    const listResponse = await request.get(`${MAILPIT}/api/v1/messages?start=0&limit=100`);
    if (listResponse.ok()) {
      const mailbox = await listResponse.json() as { messages?: Array<{ ID: string; Subject: string; To?: Array<{ Address: string }> }> };
      const message = mailbox.messages?.find((item) => item.Subject === subject
        && item.To?.some((recipient) => recipient.Address.toLowerCase() === email.toLowerCase()));
      if (message) {
        const rawResponse = await request.get(`${MAILPIT}/api/v1/message/${encodeURIComponent(message.ID)}/raw`);
        if (rawResponse.ok()) {
          const raw = await rawResponse.text();
          const match = linkPattern.exec(raw);
          if (match?.[1]) return match[1];
        }
      }
    }
    await new Promise((resolve) => setTimeout(resolve, 250));
  }
  throw new Error('Expected account message did not arrive through the disposable mail service.');
}

test('real PostgreSQL account journey: registration, verification, login, logout, reset and session revocation', async ({ page, request, browser }) => {
  test.setTimeout(90_000);
  const email = `wp0-${crypto.randomUUID()}@example.invalid`;
  const initialPassword = 'Makerverse-E2E-account-20261213!';
  const replacementPassword = 'Makerverse-E2E-reset-20261213!';
  const finalPassword = 'Makerverse-E2E-changed-20261213!';

  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/#/auth');
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
  await captureVisual(page, 'auth-sign-in-mobile');
  await page.getByRole('button', { name: 'Create an account' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(initialPassword);
  const authTransportTrace: string[] = [];
  page.on('request', (request) => {
    const path = new URL(request.url()).pathname;
    if (path.startsWith('/api/v1/auth/')) authTransportTrace.push(`started ${request.method()} ${path}`);
  });
  page.on('response', (response) => {
    const path = new URL(response.url()).pathname;
    if (path.startsWith('/api/v1/auth/')) authTransportTrace.push(`${response.request().method()} ${path} HTTP ${response.status()}`);
  });
  page.on('requestfailed', (request) => {
    const path = new URL(request.url()).pathname;
    if (path.startsWith('/api/v1/auth/')) authTransportTrace.push(`${request.method()} ${path} network failure: ${request.failure()?.errorText ?? 'unknown'}`);
  });
  await page.getByRole('button', { name: 'Create account' }).click();
  const registrationNotice = page.getByRole('status');
  const registrationError = page.getByRole('alert');
  try {
    await expect.poll(async () => (await registrationNotice.count()) > 0 || (await registrationError.count()) > 0).toBe(true);
  } catch {
    throw new Error(`Registration did not settle. Auth endpoint trace: ${authTransportTrace.join('; ') || 'no auth request observed'}`);
  }
  if (await registrationError.count()) {
    throw new Error(`Registration failed. Auth endpoint trace: ${authTransportTrace.join('; ') || 'no auth response or request failure observed'}`);
  }
  await expect(registrationNotice).toContainText('If this address can be registered');
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();

  const verificationToken = await waitForToken(request, email, 'Verify your MAKERVERSE account', verifyPattern);
  await page.goto(`/#/verify-email?token=${encodeURIComponent(verificationToken)}`);
  await expect(page.getByRole('heading', { name: 'Verify your email' })).toBeVisible();
  await captureVisual(page, 'auth-verify-mobile');
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect(page.getByRole('status')).toContainText('Your email is verified and you are signed in');
  await expect(page.getByText(email, { exact: true })).toBeVisible();

  await page.reload();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  expect(await page.evaluate(async () => (await fetch('/api/v1/auth/session', { credentials: 'same-origin' })).status)).toBe(200);
  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
  expect(await page.evaluate(async () => (await fetch('/api/v1/auth/session', { credentials: 'same-origin' })).status)).toBe(401);

  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(initialPassword);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
  await page.getByRole('button', { name: 'Forgot password?' }).click();
  await page.getByLabel('Email address').fill(email);
  await page.getByRole('button', { name: 'Send reset instructions' }).click();
  await expect(page.getByRole('status')).toContainText('If this address is associated with an account');

  const resetToken = await waitForToken(request, email, 'Reset your MAKERVERSE password', resetPattern);
  await page.goto(`/#/reset-password?token=${encodeURIComponent(resetToken)}`);
  await expect(page.getByRole('heading', { name: 'Choose a new password' })).toBeVisible();
  await captureVisual(page, 'auth-reset-mobile');
  await page.getByRole('textbox', { name: 'New password' }).fill(replacementPassword);
  await page.getByRole('button', { name: 'Set new password' }).click();
  await expect(page.getByRole('status')).toContainText('Your password has been changed');

  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(replacementPassword);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  expect(await page.evaluate(async () => (await fetch('/api/v1/auth/session', { credentials: 'same-origin' })).status)).toBe(200);

  const secondContext = await browser.newContext({ viewport: { width: 390, height: 844 } });
  await paceAuthRequests(secondContext);
  const secondSession = await secondContext.newPage();
  await secondSession.setViewportSize({ width: 390, height: 844 });
  await secondSession.goto('/#/auth');
  await secondSession.getByLabel('Email address').fill(email);
  await secondSession.getByLabel('Password').fill(replacementPassword);
  await secondSession.getByRole('button', { name: 'Sign in' }).click();
  await expect(secondSession.getByRole('heading', { name: 'Your account' })).toBeVisible();
  await secondSession.getByRole('button', { name: 'Change password' }).click();
  await secondSession.getByLabel('Current password').fill(replacementPassword);
  await secondSession.getByLabel('New password').fill(finalPassword);
  await secondSession.getByRole('button', { name: 'Update password' }).click();
  await expect(secondSession.getByRole('status')).toContainText('your session was refreshed');
  expect(await secondSession.evaluate(async () => (await fetch('/api/v1/auth/session', { credentials: 'same-origin' })).status)).toBe(200);
  await secondContext.close();

  await page.getByRole('button', { name: 'Change password' }).click();
  await page.getByLabel('Current password').fill(replacementPassword);
  await page.getByLabel('New password').fill('Makerverse-E2E-expired-session-20261213!');
  await page.getByRole('button', { name: 'Update password' }).click();
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
  await expect(page.getByRole('status')).toContainText('Your session expired or is no longer valid');
  expect(await page.evaluate(async () => (await fetch('/api/v1/auth/session', { credentials: 'same-origin' })).status)).toBe(401);

  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(finalPassword);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('heading', { name: 'Your account' })).toBeVisible();
  expect(await page.evaluate(async () => (await fetch('/api/v1/auth/session', { credentials: 'same-origin' })).status)).toBe(200);
  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page.getByRole('heading', { name: 'Welcome back' })).toBeVisible();
});

test('authentication screens support visible keyboard focus and pass axe checks at phone width', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.goto('/#/auth');
  const skipLink = page.getByRole('link', { name: 'Skip to main content' });
  await expect(skipLink).toBeVisible();
  await page.keyboard.press('Tab');
  await expect(skipLink).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.locator('#auth-main')).toBeFocused();

  const check = async (label: string) => {
    const result = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']).analyze();
    expect(result.violations.map(({ id, impact }) => ({ id, impact })), label).toEqual([]);
  };
  await check('sign-in screen');
  await page.getByRole('button', { name: 'Create an account' }).click();
  await check('registration screen');
  await page.getByRole('button', { name: 'Back to sign in' }).click();
  await page.getByRole('button', { name: 'Forgot password?' }).click();
  await check('reset-request screen');
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBeTruthy();
});

test('verification link retains its token through StrictMode and removes it from the address bar', async ({ page }) => {
  const token = 'A'.repeat(43);
  let submitted = false;
  await page.route('**/api/v1/auth/registrations/verify', async (route) => {
    submitted = route.request().postDataJSON().token === token;
    await route.fulfill({ status: 400, contentType: 'application/problem+json', body: '{}' });
  });
  await page.goto(`/#/verify-email?token=${token}`);
  await expect(page.getByRole('heading', { name: 'Verify your email' })).toBeVisible();
  await expect.poll(() => new URL(page.url()).hash).toBe('#/auth');
  await page.getByRole('button', { name: 'Verify email' }).click();
  await expect.poll(() => submitted).toBe(true);
  await expect(page.getByRole('alert')).toBeVisible();
});
